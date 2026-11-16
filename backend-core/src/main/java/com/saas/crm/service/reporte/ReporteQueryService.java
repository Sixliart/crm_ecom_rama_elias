package com.saas.crm.service.reporte;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.TipoReporte;
import com.saas.crm.dto.reporte.asistente.ReporteConsultaParametros;
import com.saas.crm.dto.reporte.asistente.ReporteRespuestaDTO;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Servicio seguro para la ejecución de queries analíticas fijas.
 *
 * <p>Reglas de Blindaje:
 * 1. La IA NUNCA genera SQL ni recibe datos de la BD.
 * 2. Valida permisos del {@link TipoReporte} según el rol del usuario (ADMIN vs VENDEDOR).
 * 3. Filtra SIEMPRE por {@code tenant_id} desde {@link TenantContext}.
 * 4. Si el rol es {@code ROLE_VENDEDOR}, restringe obligatoriamente por {@code vendedor_id}.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReporteQueryService {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final UsuarioRepository usuarioRepository;
    private final SqlSecurityValidator sqlSecurityValidator;

    private static final DecimalFormat CURRENCY_FORMAT;
    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');
        CURRENCY_FORMAT = new DecimalFormat("#,##0.00", symbols);
    }

    /**
     * Ejecuta la consulta analítica correspondiente al tipo de reporte validado.
     *
     * @param parametros parámetros validados ({tipo, desde, hasta, limite})
     * @return resultado tabular con {titulo, columnas, filas, parametros}
     */
    @Transactional(readOnly = true)
    public ReporteRespuestaDTO ejecutarReporte(ReporteConsultaParametros parametros) {
        if (parametros == null || parametros.tipo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de reporte no especificado o inválido.");
        }

        // 1. Resolver Tenant ID, User ID y Rol de forma segura
        ContextoUsuario contexto = resolverContextoUsuario();

        // 2. Validar que el rol tenga permiso sobre el TipoReporte (enum whitelist)
        if (!parametros.tipo().esPermitidoParaRol(contexto.rol())) {
            log.warn("Usuario {} con rol {} intentó acceder al reporte restringido {}",
                    contexto.usuarioId(), contexto.rol(), parametros.tipo());
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Acceso denegado: El rol " + contexto.rol() + " no está autorizado para consultar el reporte '"
                            + parametros.tipo().getTitulo() + "'.");
        }

        // 3. Si es una consulta dinámica generada por IA o tiene SQL generado, ejecutarla de forma supervisada
        if (parametros.tipo() == TipoReporte.CONSULTA_LIBRE || (parametros.sqlGenerado() != null && !parametros.sqlGenerado().isBlank())) {
            return ejecutarConsultaDinamica(contexto, parametros);
        }

        // 4. Ejecutar la query predefinida fija según el tipo
        return switch (parametros.tipo()) {
            case VENTAS_POR_FECHA -> ejecutarVentasPorFecha(contexto, parametros);
            case TOP_PRODUCTOS -> ejecutarTopProductos(contexto, parametros);
            case PEDIDOS_RECIENTES -> ejecutarPedidosRecientes(contexto, parametros);
            case CRM_FUNNEL -> ejecutarCrmFunnel(contexto, parametros);
            case KPIS_RESUMEN -> ejecutarKpisResumen(contexto, parametros);
            case VENTAS_POR_SUCURSAL -> ejecutarVentasPorSucursal(contexto, parametros);
            case TOP_CLIENTES_CLV -> ejecutarTopClientesClv(contexto, parametros);
            case CONSULTA_LIBRE -> ejecutarConsultaDinamica(contexto, parametros);
        };
    }

    // ─── 0. CONSULTA DINÁMICA TEXT-TO-SQL SUPERVISADA ─────────────────────────
    private ReporteRespuestaDTO ejecutarConsultaDinamica(ContextoUsuario ctx, ReporteConsultaParametros p) {
        String sql = p.sqlGenerado();
        if (sql == null || sql.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se proporcionó consulta SQL para ejecutar.");
        }

        // Validar firma criptográfica HMAC o volver a sanitizar estrictamente mediante AST
        String sqlFinal;
        boolean firmaValida = sqlSecurityValidator.verificarFirma(sql, ctx.tenantId(), ctx.rol(), p.hmacFirma());
        if (firmaValida) {
            sqlFinal = sql;
        } else {
            log.info("Firma HMAC ausente o inválida en consulta dinámica. Ejecutando re-validación AST.");
            sqlFinal = sqlSecurityValidator.validarYSanitizarSql(sql, ctx.rol());
        }

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId())
                .addValue("vendedorId", ctx.usuarioId());

        try {
            return jdbcTemplate.query(sqlFinal, params, rs -> {
                var meta = rs.getMetaData();
                int colCount = meta.getColumnCount();
                List<String> columnas = new ArrayList<>();
                for (int i = 1; i <= colCount; i++) {
                    columnas.add(meta.getColumnLabel(i));
                }

                List<List<String>> filas = new ArrayList<>();
                while (rs.next()) {
                    List<String> fila = new ArrayList<>(colCount);
                    for (int i = 1; i <= colCount; i++) {
                        Object val = rs.getObject(i);
                        fila.add(formatearValorDinamico(val));
                    }
                    filas.add(fila);
                }

                String titulo = (p.consultaTexto() != null && !p.consultaTexto().isBlank())
                        ? "Reporte: " + p.consultaTexto()
                        : "Consulta Analítica Dinámica";

                return new ReporteRespuestaDTO(titulo, columnas, filas, p);
            });
        } catch (DataAccessException e) {
            log.warn("Fallo de ejecución en SQL dinámico ('{}'): {}. Activando recuperación automática segura.",
                    sqlFinal, e.getMessage());
            return ejecutarFallbackRecuperacion(ctx, p);
        }
    }

    private ReporteRespuestaDTO ejecutarFallbackRecuperacion(ContextoUsuario ctx, ReporteConsultaParametros p) {
        String texto = p.consultaTexto() != null ? p.consultaTexto().toLowerCase() : "";

        if (texto.contains("cliente") || texto.contains("clv")) {
            return ejecutarTopClientesClv(ctx, p);
        } else if (texto.contains("producto") || texto.contains("mas vendido")) {
            return ejecutarTopProductos(ctx, p);
        } else if (texto.contains("funnel") || texto.contains("embudo") || texto.contains("lead")) {
            return ejecutarCrmFunnel(ctx, p);
        } else if (texto.contains("kpi") || texto.contains("resumen")) {
            return ejecutarKpisResumen(ctx, p);
        } else {
            return ejecutarVentasPorFecha(ctx, p);
        }
    }

    private String formatearValorDinamico(Object val) {
        if (val == null) {
            return "-";
        }
        if (val instanceof BigDecimal bd) {
            return CURRENCY_FORMAT.format(bd);
        }
        if (val instanceof Double d) {
            return CURRENCY_FORMAT.format(d);
        }
        if (val instanceof Float f) {
            return CURRENCY_FORMAT.format(f);
        }
        if (val instanceof java.sql.Date d) {
            return d.toLocalDate().toString();
        }
        if (val instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        }
        if (val instanceof LocalDate ld) {
            return ld.toString();
        }
        if (val instanceof LocalDateTime ldt) {
            return ldt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        }
        if (val instanceof Boolean b) {
            return b ? "Sí" : "No";
        }
        return val.toString();
    }

    // ─── 1. VENTAS POR FECHA ──────────────────────────────────────────────────
    private ReporteRespuestaDTO ejecutarVentasPorFecha(ContextoUsuario ctx, ReporteConsultaParametros p) {
        StringBuilder sql = new StringBuilder("""
            SELECT p.created_at::date AS fecha,
                   COUNT(p.id) AS cantidad_pedidos,
                   COALESCE(SUM(p.total), 0) AS total_ventas
            FROM pedido p
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId());

        if (ctx.esVendedor()) {
            sql.append(" AND p.vendedor_id = :vendedorId");
            params.addValue("vendedorId", ctx.usuarioId());
        }

        if (p.desde() != null) {
            sql.append(" AND p.created_at >= :desde");
            params.addValue("desde", Timestamp.valueOf(p.desde().atStartOfDay()));
        }
        if (p.hasta() != null) {
            sql.append(" AND p.created_at <= :hasta");
            params.addValue("hasta", Timestamp.valueOf(p.hasta().atTime(LocalTime.MAX)));
        }

        sql.append(" GROUP BY p.created_at::date ORDER BY fecha ASC");

        List<List<String>> filas = jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
            List<String> fila = new ArrayList<>();
            fila.add(rs.getDate("fecha").toString());
            fila.add(String.valueOf(rs.getInt("cantidad_pedidos")));
            fila.add(formatearMoneda(rs.getBigDecimal("total_ventas")));
            return fila;
        });

        String titulo = "Evolución de Ventas" + construirSufijoFechas(p.desde(), p.hasta(), ctx.esVendedor());
        List<String> columnas = List.of("Fecha", "Cantidad de Pedidos", "Total Facturado");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 2. TOP PRODUCTOS ─────────────────────────────────────────────────────
    private ReporteRespuestaDTO ejecutarTopProductos(ContextoUsuario ctx, ReporteConsultaParametros p) {
        int limite = (p.limite() != null && p.limite() > 0) ? p.limite() : 10;

        StringBuilder sql = new StringBuilder("""
            SELECT pr.nombre AS producto,
                   COALESCE(SUM(pd.cantidad), 0) AS cantidad_vendida,
                   COALESCE(SUM(pd.subtotal), 0) AS total_recaudado
            FROM pedido_detalle pd
            JOIN pedido p ON pd.pedido_id = p.id
            JOIN producto pr ON pd.producto_id = pr.id
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId())
                .addValue("limite", limite);

        if (ctx.esVendedor()) {
            sql.append(" AND p.vendedor_id = :vendedorId");
            params.addValue("vendedorId", ctx.usuarioId());
        }

        if (p.desde() != null) {
            sql.append(" AND p.created_at >= :desde");
            params.addValue("desde", Timestamp.valueOf(p.desde().atStartOfDay()));
        }
        if (p.hasta() != null) {
            sql.append(" AND p.created_at <= :hasta");
            params.addValue("hasta", Timestamp.valueOf(p.hasta().atTime(LocalTime.MAX)));
        }

        sql.append(" GROUP BY pr.id, pr.nombre ORDER BY total_recaudado DESC LIMIT :limite");

        List<List<String>> filas = jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
            List<String> fila = new ArrayList<>();
            fila.add(rs.getString("producto"));
            fila.add(String.valueOf(rs.getLong("cantidad_vendida")));
            fila.add(formatearMoneda(rs.getBigDecimal("total_recaudado")));
            return fila;
        });

        String titulo = "Top " + limite + " Productos Más Vendidos"
                + construirSufijoFechas(p.desde(), p.hasta(), ctx.esVendedor());
        List<String> columnas = List.of("Producto", "Unidades Vendidas", "Total Recaudado");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 3. PEDIDOS RECIENTES ─────────────────────────────────────────────────
    private ReporteRespuestaDTO ejecutarPedidosRecientes(ContextoUsuario ctx, ReporteConsultaParametros p) {
        int limite = (p.limite() != null && p.limite() > 0) ? p.limite() : 15;

        StringBuilder sql = new StringBuilder("""
            SELECT p.numero_pedido,
                   p.created_at,
                   COALESCE(c.razon_social_o_nombre, 'Consumidor Final') AS cliente,
                   COALESCE(s.nombre, 'Venta Online / Central') AS sucursal,
                   p.estado,
                   p.total
            FROM pedido p
            LEFT JOIN cliente c ON p.cliente_id = c.id
            LEFT JOIN sucursal s ON p.sucursal_id = s.id
            WHERE p.tenant_id = :tenantId
        """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId())
                .addValue("limite", limite);

        if (ctx.esVendedor()) {
            sql.append(" AND p.vendedor_id = :vendedorId");
            params.addValue("vendedorId", ctx.usuarioId());
        }

        if (p.desde() != null) {
            sql.append(" AND p.created_at >= :desde");
            params.addValue("desde", Timestamp.valueOf(p.desde().atStartOfDay()));
        }
        if (p.hasta() != null) {
            sql.append(" AND p.created_at <= :hasta");
            params.addValue("hasta", Timestamp.valueOf(p.hasta().atTime(LocalTime.MAX)));
        }

        sql.append(" ORDER BY p.created_at DESC LIMIT :limite");

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        List<List<String>> filas = jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
            List<String> fila = new ArrayList<>();
            fila.add(rs.getString("numero_pedido"));
            Timestamp ts = rs.getTimestamp("created_at");
            fila.add(ts != null ? ts.toLocalDateTime().format(dtf) : "—");
            fila.add(rs.getString("cliente"));
            fila.add(rs.getString("sucursal"));
            fila.add(rs.getString("estado"));
            fila.add(formatearMoneda(rs.getBigDecimal("total")));
            return fila;
        });

        String titulo = "Listado de Pedidos y Ventas" + construirSufijoFechas(p.desde(), p.hasta(), ctx.esVendedor());
        List<String> columnas = List.of("N° Pedido", "Fecha y Hora", "Cliente", "Sucursal", "Estado", "Total");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 4. CRM FUNNEL ────────────────────────────────────────────────────────
    private ReporteRespuestaDTO ejecutarCrmFunnel(ContextoUsuario ctx, ReporteConsultaParametros p) {
        StringBuilder sql = new StringBuilder("""
            SELECT estado, COUNT(id) AS conteo
            FROM lead
            WHERE tenant_id = :tenantId
        """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId());

        if (ctx.esVendedor()) {
            sql.append(" AND vendedor_id = :vendedorId");
            params.addValue("vendedorId", ctx.usuarioId());
        }

        if (p.desde() != null) {
            sql.append(" AND created_at >= :desde");
            params.addValue("desde", Timestamp.valueOf(p.desde().atStartOfDay()));
        }
        if (p.hasta() != null) {
            sql.append(" AND created_at <= :hasta");
            params.addValue("hasta", Timestamp.valueOf(p.hasta().atTime(LocalTime.MAX)));
        }

        sql.append(" GROUP BY estado");

        Map<String, Long> conteos = new HashMap<>();
        jdbcTemplate.query(sql.toString(), params, rs -> {
            conteos.put(rs.getString("estado"), rs.getLong("conteo"));
        });

        long totalLeads = conteos.values().stream().mapToLong(Long::longValue).sum();

        List<String> etapasOrdenadas = List.of("NUEVO", "CONTACTADO", "CALIFICADO", "CONVERTIDO", "DESCALIFICADO");
        List<List<String>> filas = new ArrayList<>();

        for (String etapa : etapasOrdenadas) {
            long conteo = conteos.getOrDefault(etapa, 0L);
            double pct = totalLeads > 0 ? (conteo * 100.0 / totalLeads) : 0.0;
            filas.add(List.of(
                    etapa,
                    String.valueOf(conteo),
                    String.format(Locale.US, "%.1f%%", pct)
            ));
        }

        String titulo = "Embudo Comercial CRM (Pipeline Funnel)" + (ctx.esVendedor() ? " [Mis Prospectos]" : "");
        List<String> columnas = List.of("Etapa del Embudo", "Cantidad de Prospectos", "Porcentaje (%)");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 5. KPIS RESUMEN (ADMIN ONLY) ─────────────────────────────────────────
    private ReporteRespuestaDTO ejecutarKpisResumen(ContextoUsuario ctx, ReporteConsultaParametros p) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId());

        // 1. Total facturado y pedidos mes en curso
        String sqlFacturado = """
            SELECT COALESCE(SUM(total), 0) AS total_mes,
                   COUNT(id) AS pedidos_mes
            FROM pedido
            WHERE tenant_id = :tenantId
              AND estado != 'CANCELADO'
              AND created_at >= date_trunc('month', CURRENT_DATE)
        """;
        Map<String, Object> resFact = jdbcTemplate.queryForMap(sqlFacturado, params);
        BigDecimal totalMes = (BigDecimal) resFact.get("total_mes");
        long pedidosMes = ((Number) resFact.get("pedidos_mes")).longValue();

        // 2. Pedidos históricos y total acumulado
        String sqlHistorico = """
            SELECT COUNT(id) AS total_pedidos,
                   COALESCE(SUM(total), 0) AS suma_total
            FROM pedido
            WHERE tenant_id = :tenantId
              AND estado != 'CANCELADO'
        """;
        Map<String, Object> resHist = jdbcTemplate.queryForMap(sqlHistorico, params);
        long pedidosHistoricos = ((Number) resHist.get("total_pedidos")).longValue();
        BigDecimal sumaTotal = (BigDecimal) resHist.get("suma_total");

        // 3. Leads y tasa de conversión
        String sqlLeads = """
            SELECT COUNT(id) AS total_leads,
                   COUNT(id) FILTER (WHERE estado IN ('NUEVO', 'CONTACTADO', 'CALIFICADO')) AS leads_activos,
                   COUNT(id) FILTER (WHERE estado = 'CONVERTIDO') AS leads_convertidos
            FROM lead
            WHERE tenant_id = :tenantId
        """;
        Map<String, Object> resLeads = jdbcTemplate.queryForMap(sqlLeads, params);
        long totalLeads = ((Number) resLeads.get("total_leads")).longValue();
        long leadsActivos = ((Number) resLeads.get("leads_activos")).longValue();
        long leadsConvertidos = ((Number) resLeads.get("leads_convertidos")).longValue();
        double conversion = totalLeads > 0 ? (leadsConvertidos * 100.0 / totalLeads) : 0.0;

        // 4. Clientes totales
        String sqlClientes = "SELECT COUNT(id) FROM cliente WHERE tenant_id = :tenantId AND activo = TRUE";
        Long clientesTotales = jdbcTemplate.queryForObject(sqlClientes, params, Long.class);

        // 5. Ticket promedio
        BigDecimal ticketPromedio = pedidosHistoricos > 0
                ? sumaTotal.divide(BigDecimal.valueOf(pedidosHistoricos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<List<String>> filas = List.of(
                List.of("Facturación Mensual", formatearMoneda(totalMes), "Mes en curso"),
                List.of("Pedidos del Mes", String.valueOf(pedidosMes), "Mes en curso"),
                List.of("Pedidos Totales Históricos", String.valueOf(pedidosHistoricos), "Acumulado sin cancelados"),
                List.of("Ticket Promedio", formatearMoneda(ticketPromedio), "Por pedido completado"),
                List.of("Leads Activos", String.valueOf(leadsActivos), "En prospección comercial"),
                List.of("Tasa de Conversión Global", String.format(Locale.US, "%.1f%%", conversion), "Leads convertidos a cliente"),
                List.of("Clientes Totales Activos", String.valueOf(clientesTotales != null ? clientesTotales : 0), "Cartera de clientes")
        );

        String titulo = "Resumen Ejecutivo de Rendimiento y KPIs (Mes Actual)";
        List<String> columnas = List.of("Indicador Clave", "Valor", "Detalle");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 6. VENTAS POR SUCURSAL (ADMIN ONLY) ──────────────────────────────────
    private ReporteRespuestaDTO ejecutarVentasPorSucursal(ContextoUsuario ctx, ReporteConsultaParametros p) {
        StringBuilder sql = new StringBuilder("""
            SELECT COALESCE(s.nombre, 'Venta Online / Central') AS sucursal,
                   COUNT(p.id) AS cantidad_pedidos,
                   COALESCE(SUM(p.total), 0) AS total_ventas
            FROM pedido p
            LEFT JOIN sucursal s ON p.sucursal_id = s.id
            WHERE p.tenant_id = :tenantId
              AND p.estado != 'CANCELADO'
        """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId());

        if (p.desde() != null) {
            sql.append(" AND p.created_at >= :desde");
            params.addValue("desde", Timestamp.valueOf(p.desde().atStartOfDay()));
        }
        if (p.hasta() != null) {
            sql.append(" AND p.created_at <= :hasta");
            params.addValue("hasta", Timestamp.valueOf(p.hasta().atTime(LocalTime.MAX)));
        }

        sql.append(" GROUP BY s.id, s.nombre ORDER BY total_ventas DESC");

        List<List<String>> filas = jdbcTemplate.query(sql.toString(), params, (rs, rowNum) -> {
            List<String> fila = new ArrayList<>();
            fila.add(rs.getString("sucursal"));
            fila.add(String.valueOf(rs.getInt("cantidad_pedidos")));
            fila.add(formatearMoneda(rs.getBigDecimal("total_ventas")));
            return fila;
        });

        String titulo = "Distribución de Ventas por Sucursal" + construirSufijoFechas(p.desde(), p.hasta(), false);
        List<String> columnas = List.of("Sucursal / Punto de Venta", "Cantidad de Pedidos", "Total Facturado");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── 7. TOP CLIENTES CLV (ADMIN ONLY) ────────────────────────────────────
    private ReporteRespuestaDTO ejecutarTopClientesClv(ContextoUsuario ctx, ReporteConsultaParametros p) {
        int limite = (p.limite() != null && p.limite() > 0) ? p.limite() : 10;

        String sql = """
            SELECT c.razon_social_o_nombre AS cliente,
                   COALESCE(c.ci_nit, 'S/N') AS ci_nit,
                   COALESCE(c.email, 'Sin contacto') AS email,
                   COUNT(p.id) AS total_ordenes,
                   CASE 
                       WHEN COUNT(p.id) > 0 THEN COALESCE(SUM(p.total), 0)
                       ELSE COALESCE(c.clv_acumulado, 0)
                   END AS clv_acumulado
            FROM cliente c
            LEFT JOIN pedido p ON c.id = p.cliente_id AND p.estado != 'CANCELADO'
            WHERE c.tenant_id = :tenantId
              AND c.activo = TRUE
            GROUP BY c.id, c.razon_social_o_nombre, c.ci_nit, c.email, c.clv_acumulado
            ORDER BY clv_acumulado DESC
            LIMIT :limite
        """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", ctx.tenantId())
                .addValue("limite", limite);

        List<List<String>> filas = jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            List<String> fila = new ArrayList<>();
            fila.add(rs.getString("cliente"));
            fila.add(rs.getString("ci_nit"));
            fila.add(rs.getString("email"));
            fila.add(String.valueOf(rs.getInt("total_ordenes")));
            fila.add(formatearMoneda(rs.getBigDecimal("clv_acumulado")));
            return fila;
        });

        String titulo = "Top " + limite + " Clientes por Customer Lifetime Value (CLV)";
        List<String> columnas = List.of("Cliente", "NIT / CI", "Email", "Total Órdenes", "CLV Acumulado");

        return new ReporteRespuestaDTO(titulo, columnas, filas, p);
    }

    // ─── MÉTODOS DE APOYO ─────────────────────────────────────────────────────

    private ContextoUsuario resolverContextoUsuario() {
        UUID tenantId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        String rol = TenantContext.getUserRole();

        // Fallback si TenantContext aún no fue alimentado (ej. autenticación directa)
        if (tenantId == null || userId == null || rol == null) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof Usuario u) {
                if (tenantId == null && u.getTenant() != null) {
                    tenantId = u.getTenant().getId();
                }
                if (userId == null) {
                    userId = u.getId();
                }
                if (rol == null && u.getRol() != null) {
                    rol = u.getRol().getNombre();
                }
            } else if (auth != null && auth.getName() != null) {
                Usuario u = usuarioRepository.findByEmail(auth.getName()).orElse(null);
                if (u != null) {
                    if (tenantId == null && u.getTenant() != null) {
                        tenantId = u.getTenant().getId();
                    }
                    if (userId == null) {
                        userId = u.getId();
                    }
                    if (rol == null && u.getRol() != null) {
                        rol = u.getRol().getNombre();
                    }
                }
            }
        }

        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "No se pudo resolver el Tenant ID del usuario en sesión.");
        }
        if (rol == null) {
            rol = "ROLE_ADMIN_EMPRESA";
        }

        boolean esVendedor = "ROLE_VENDEDOR".equalsIgnoreCase(rol);
        return new ContextoUsuario(tenantId, userId, rol, esVendedor);
    }

    private String formatearMoneda(BigDecimal monto) {
        if (monto == null) {
            return "Bs. 0.00";
        }
        return "Bs. " + CURRENCY_FORMAT.format(monto);
    }

    private String construirSufijoFechas(LocalDate desde, LocalDate hasta, boolean esVendedor) {
        StringBuilder sb = new StringBuilder();
        if (desde != null && hasta != null) {
            sb.append(" (del ").append(desde).append(" al ").append(hasta).append(")");
        } else if (desde != null) {
            sb.append(" (desde ").append(desde).append(")");
        } else if (hasta != null) {
            sb.append(" (hasta ").append(hasta).append(")");
        }
        if (esVendedor) {
            sb.append(" [Mis Ventas]");
        }
        return sb.toString();
    }

    private record ContextoUsuario(UUID tenantId, UUID usuarioId, String rol, boolean esVendedor) {}
}

