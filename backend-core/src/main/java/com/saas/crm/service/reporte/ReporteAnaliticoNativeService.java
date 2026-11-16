package com.saas.crm.service.reporte;

import com.saas.crm.dto.reporte.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Servicio autónomo de cálculo analítico y reportes ejecutivos en Spring Boot.
 *
 * <p>Ejecuta agregaciones SQL optimizadas directamente contra PostgreSQL,
 * eliminando la dependencia obligatoria de microservicios externos (FastAPI/Python)
 * para el funcionamiento estándar del ERP/CRM SaaS.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReporteAnaliticoNativeService {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    private static final List<String> ETAPAS_ESTANDAR_FUNNEL = List.of(
            "NUEVO", "CONTACTADO", "CALIFICADO", "CONVERTIDO", "DESCALIFICADO"
    );

    /**
     * Retorna los KPIs ejecutivos del mes en curso para el tenant autenticado.
     */
    @Transactional(readOnly = true)
    public KpiResumenDTO obtenerKpisResumen(UUID tenantId) {
        log.info("Calculando KPIs ejecutivos nativos para tenant: {}", tenantId);
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);

        // 1. Facturación del mes en curso y pedidos del mes
        String sqlMes = """
            SELECT COALESCE(SUM(total), 0) AS total_mes,
                   COUNT(id) AS pedidos_mes
            FROM pedido
            WHERE tenant_id = :tenantId
              AND estado != 'CANCELADO'
              AND created_at >= date_trunc('month', CURRENT_DATE)
        """;

        var kpiMes = jdbcTemplate.query(sqlMes, params, rs -> {
            if (rs.next()) {
                BigDecimal tot = rs.getBigDecimal("total_mes");
                return (tot != null ? tot : BigDecimal.ZERO);
            }
            return BigDecimal.ZERO;
        });

        // 2. Pedidos totales históricos y suma total facturada
        String sqlHistorico = """
            SELECT COUNT(id) AS total_pedidos,
                   COALESCE(SUM(total), 0) AS suma_total
            FROM pedido
            WHERE tenant_id = :tenantId
              AND estado != 'CANCELADO'
        """;

        var kpiHist = jdbcTemplate.query(sqlHistorico, params, rs -> {
            if (rs.next()) {
                long pedidos = rs.getLong("total_pedidos");
                BigDecimal suma = rs.getBigDecimal("suma_total");
                return new AbstractMap.SimpleEntry<>(pedidos, suma != null ? suma : BigDecimal.ZERO);
            }
            return new AbstractMap.SimpleEntry<>(0L, BigDecimal.ZERO);
        });

        long pedidosTotales = kpiHist != null ? kpiHist.getKey() : 0L;
        BigDecimal sumaTotal = kpiHist != null ? kpiHist.getValue() : BigDecimal.ZERO;

        // 3. Leads y tasa de conversión
        String sqlLeads = """
            SELECT COUNT(id) AS total_leads,
                   COUNT(id) FILTER (WHERE estado IN ('NUEVO', 'CONTACTADO', 'CALIFICADO')) AS leads_activos,
                   COUNT(id) FILTER (WHERE estado = 'CONVERTIDO') AS leads_convertidos
            FROM lead
            WHERE tenant_id = :tenantId
        """;

        var leadsData = jdbcTemplate.query(sqlLeads, params, rs -> {
            if (rs.next()) {
                long tot = rs.getLong("total_leads");
                long act = rs.getLong("leads_activos");
                long conv = rs.getLong("leads_convertidos");
                double tasa = (tot > 0) ? Math.round((conv * 100.0 / tot) * 100.0) / 100.0 : 0.0;
                return new Object[]{act, tasa};
            }
            return new Object[]{0L, 0.0};
        });

        long leadsActivos = (leadsData != null && leadsData.length > 0) ? (Long) leadsData[0] : 0L;
        double tasaConversion = (leadsData != null && leadsData.length > 1) ? (Double) leadsData[1] : 0.0;

        // 4. Clientes totales activos
        String sqlClientes = "SELECT COUNT(id) AS total_clientes FROM cliente WHERE tenant_id = :tenantId AND activo = true";
        Long clientesTotales = jdbcTemplate.query(sqlClientes, params, rs -> rs.next() ? rs.getLong("total_clientes") : 0L);
        if (clientesTotales == null) {
            clientesTotales = 0L;
        }

        // 5. Ticket promedio
        BigDecimal ticketPromedio = (pedidosTotales > 0)
                ? sumaTotal.divide(BigDecimal.valueOf(pedidosTotales), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new KpiResumenDTO(
                kpiMes != null ? kpiMes : BigDecimal.ZERO,
                pedidosTotales,
                leadsActivos,
                tasaConversion,
                clientesTotales,
                ticketPromedio
        );
    }

    /**
     * Retorna análisis cronológico de ventas, ventas por sucursal y top productos más vendidos.
     */
    @Transactional(readOnly = true)
    public VentasRendimientoDTO obtenerVentasRendimiento(UUID tenantId, LocalDate fechaInicio, LocalDate fechaFin) {
        log.info("Calculando rendimiento de ventas nativo para tenant: {} (desde: {}, hasta: {})",
                tenantId, fechaInicio, fechaFin);

        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);
        StringBuilder dateFilter = new StringBuilder();

        if (fechaInicio != null) {
            dateFilter.append(" AND p.created_at >= :fechaInicio");
            params.addValue("fechaInicio", Timestamp.valueOf(fechaInicio.atStartOfDay()));
        }
        if (fechaFin != null) {
            dateFilter.append(" AND p.created_at <= :fechaFin");
            params.addValue("fechaFin", Timestamp.valueOf(fechaFin.atTime(LocalTime.MAX)));
        }

        // 1. Agrupación cronológica por fecha (YYYY-MM-DD)
        String sqlPorFecha = """
            SELECT TO_CHAR(p.created_at, 'YYYY-MM-DD') AS fecha,
                   COALESCE(SUM(p.total), 0) AS total_ventas,
                   COUNT(p.id) AS cantidad_pedidos
            FROM pedido p
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """ + dateFilter + " GROUP BY TO_CHAR(p.created_at, 'YYYY-MM-DD') ORDER BY fecha ASC";

        List<VentasPorFechaDTO> ventasPorFecha = jdbcTemplate.query(sqlPorFecha, params, (rs, rowNum) ->
                new VentasPorFechaDTO(
                        rs.getString("fecha"),
                        rs.getBigDecimal("total_ventas"),
                        rs.getLong("cantidad_pedidos")
                )
        );

        // 2. Agrupación por sucursales
        String sqlPorSucursal = """
            SELECT s.id AS sucursal_id,
                   COALESCE(s.nombre, 'Venta Online / Central') AS sucursal_nombre,
                   COALESCE(SUM(p.total), 0) AS total_ventas,
                   COUNT(p.id) AS cantidad_pedidos
            FROM pedido p
            LEFT JOIN sucursal s ON p.sucursal_id = s.id
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """ + dateFilter + " GROUP BY s.id, s.nombre ORDER BY total_ventas DESC";

        List<VentasPorSucursalDTO> ventasPorSucursal = jdbcTemplate.query(sqlPorSucursal, params, (rs, rowNum) -> {
            Integer sucId = rs.getObject("sucursal_id") != null ? rs.getInt("sucursal_id") : null;
            return new VentasPorSucursalDTO(
                    sucId,
                    rs.getString("sucursal_nombre"),
                    rs.getBigDecimal("total_ventas"),
                    rs.getLong("cantidad_pedidos")
            );
        });

        // 3. Top 10 productos más vendidos
        String sqlTopProductos = """
            SELECT pr.id::text AS producto_id,
                   pr.nombre AS nombre,
                   COALESCE(SUM(pd.cantidad), 0) AS cantidad_vendida,
                   COALESCE(SUM(pd.subtotal), 0) AS total_recaudado
            FROM pedido_detalle pd
            JOIN pedido p ON pd.pedido_id = p.id
            JOIN producto pr ON pd.producto_id = pr.id
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """ + dateFilter + " GROUP BY pr.id, pr.nombre ORDER BY total_recaudado DESC LIMIT 10";

        List<TopProductoDTO> topProductos = jdbcTemplate.query(sqlTopProductos, params, (rs, rowNum) ->
                new TopProductoDTO(
                        rs.getString("producto_id"),
                        rs.getString("nombre"),
                        rs.getLong("cantidad_vendida"),
                        rs.getBigDecimal("total_recaudado")
                )
        );

        BigDecimal totalVentasPeriodo = ventasPorFecha.stream()
                .map(VentasPorFechaDTO::totalVentas)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long totalPedidosPeriodo = ventasPorFecha.stream()
                .mapToLong(VentasPorFechaDTO::cantidadPedidos)
                .sum();

        return new VentasRendimientoDTO(
                ventasPorFecha,
                ventasPorSucursal,
                topProductos,
                totalVentasPeriodo,
                totalPedidosPeriodo
        );
    }

    /**
     * Retorna el embudo de conversión CRM (Pipeline Funnel).
     */
    @Transactional(readOnly = true)
    public CrmFunnelDTO obtenerCrmFunnel(UUID tenantId) {
        log.info("Calculando CRM Funnel nativo para tenant: {}", tenantId);
        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);

        String sql = """
            SELECT estado, COUNT(id) AS conteo
            FROM lead
            WHERE tenant_id = :tenantId
            GROUP BY estado
        """;

        Map<String, Long> conteos = new HashMap<>();
        jdbcTemplate.query(sql, params, rs -> {
            conteos.put(rs.getString("estado"), rs.getLong("conteo"));
        });

        long totalLeads = conteos.values().stream().mapToLong(Long::longValue).sum();
        long leadsConvertidos = conteos.getOrDefault("CONVERTIDO", 0L);
        double tasaConversion = (totalLeads > 0)
                ? Math.round((leadsConvertidos * 100.0 / totalLeads) * 100.0) / 100.0
                : 0.0;

        List<CrmFunnelEtapaDTO> etapas = new ArrayList<>();
        for (String etapa : ETAPAS_ESTANDAR_FUNNEL) {
            long c = conteos.getOrDefault(etapa, 0L);
            double pct = (totalLeads > 0) ? Math.round((c * 100.0 / totalLeads) * 100.0) / 100.0 : 0.0;
            etapas.add(new CrmFunnelEtapaDTO(etapa, c, pct));
        }

        return new CrmFunnelDTO(etapas, totalLeads, leadsConvertidos, tasaConversion);
    }

    /**
     * Retorna el ranking de clientes por Customer Lifetime Value (CLV).
     */
    @Transactional(readOnly = true)
    public ClvRankingDTO obtenerClv(UUID tenantId, Integer limit) {
        int lim = (limit != null && limit > 0) ? Math.min(limit, 100) : 10;
        log.info("Calculando ranking CLV nativo para tenant: {} (limit: {})", tenantId, lim);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", tenantId)
                .addValue("limit", lim);

        String sql = """
            SELECT 
                c.id::text AS cliente_id,
                c.razon_social_o_nombre AS razon_social,
                c.ci_nit,
                c.email,
                CASE 
                    WHEN COUNT(p.id) > 0 THEN COALESCE(SUM(p.total), 0)
                    ELSE COALESCE(c.clv_acumulado, 0)
                END AS clv_acumulado,
                COUNT(p.id) AS total_ordenes,
                COALESCE(SUM(p.total), 0) AS total_pedidos
            FROM cliente c
            LEFT JOIN pedido p ON c.id = p.cliente_id AND p.estado != 'CANCELADO'
            WHERE c.tenant_id = :tenantId
              AND c.activo = TRUE
            GROUP BY c.id, c.razon_social_o_nombre, c.ci_nit, c.email, c.clv_acumulado
            ORDER BY clv_acumulado DESC, total_pedidos DESC
            LIMIT :limit
        """;

        List<ClienteClvDTO> clientes = jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            BigDecimal clv = rs.getBigDecimal("clv_acumulado");
            if (clv == null) clv = BigDecimal.ZERO;
            long ordenes = rs.getLong("total_ordenes");
            BigDecimal totalPedidos = rs.getBigDecimal("total_pedidos");
            if (totalPedidos == null) totalPedidos = BigDecimal.ZERO;

            BigDecimal ticketPromedio;
            if (ordenes > 0) {
                ticketPromedio = totalPedidos.divide(BigDecimal.valueOf(ordenes), 2, RoundingMode.HALF_UP);
            } else if (clv.compareTo(BigDecimal.ZERO) > 0) {
                ticketPromedio = clv;
            } else {
                ticketPromedio = BigDecimal.ZERO;
            }

            return new ClienteClvDTO(
                    rs.getString("cliente_id"),
                    rs.getString("razon_social"),
                    rs.getString("ci_nit"),
                    rs.getString("email"),
                    clv,
                    ordenes,
                    ticketPromedio
            );
        });

        BigDecimal clvTotal = clientes.stream()
                .map(ClienteClvDTO::clvAcumulado)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal clvPromedio = clientes.isEmpty()
                ? BigDecimal.ZERO
                : clvTotal.divide(BigDecimal.valueOf(clientes.size()), 2, RoundingMode.HALF_UP);

        return new ClvRankingDTO(clientes, clientes.size(), clvTotal, clvPromedio);
    }
}
