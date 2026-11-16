package com.saas.crm.service.dashboard;

import com.saas.crm.domain.entity.DashboardConfig;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.Widget;
import com.saas.crm.dto.dashboard.DashboardConfigItemDTO;
import com.saas.crm.dto.dashboard.DashboardWidgetResponseDTO;
import com.saas.crm.repository.DashboardConfigRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final DashboardConfigRepository dashboardConfigRepository;
    private final UsuarioRepository usuarioRepository;
    private final TenantRepository tenantRepository;

    /**
     * Obtiene los datos analíticos del widget especificado aplicando aislamiento multi-tenant
     * y restricciones estrictas por rol.
     */
    @Transactional(readOnly = true)
    public DashboardWidgetResponseDTO obtenerDatosWidget(String widgetParam, LocalDate fechaInicio, LocalDate fechaFin) {
        return obtenerDatosWidget(widgetParam, fechaInicio, fechaFin, null);
    }

    @Transactional(readOnly = true)
    public DashboardWidgetResponseDTO obtenerDatosWidget(String widgetParam, LocalDate fechaInicio, LocalDate fechaFin, UUID tenantIdOverride) {
        Widget widget = Widget.fromString(widgetParam)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Widget no reconocido: '" + widgetParam + "'. Widgets válidos: " + Arrays.toString(Widget.values())));

        ContextoUsuario ctx = resolverContextoUsuario(tenantIdOverride);

        // 1. Validar permisos del rol sobre el widget
        if (!widget.esPermitidoParaRol(ctx.rol())) {
            log.warn("Usuario {} con rol {} intentó acceder al widget no autorizado {}",
                    ctx.usuarioId(), ctx.rol(), widget.name());
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Acceso denegado: El rol " + ctx.rol() + " no está autorizado para visualizar el widget '"
                            + widget.getTitulo() + "'.");
        }

        // 2. Normalizar fechas de filtro y resolver rango comparativo estricto
        LocalDate fFin = (fechaFin != null) ? fechaFin : LocalDate.now();
        LocalDate fInicio = (fechaInicio != null) ? fechaInicio : fFin.withDayOfMonth(1);

        RangoComparativo rango = resolverRangoComparativo(fInicio, fFin);
        LocalDateTime desde = rango.desdeActual();
        LocalDateTime hasta = rango.hastaActual();
        long diasRango = rango.diasRango();

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("widget", widget.name());
        metadata.put("fechaInicio", fInicio.toString());
        metadata.put("fechaFin", fFin.toString());
        metadata.put("diasRango", diasRango);
        metadata.put("escala", rango.escala());
        metadata.put("fechaInicioActual", rango.fInicioActual().toString());
        metadata.put("fechaFinActual", rango.fFinActual().toString());
        metadata.put("fechaInicioAnterior", rango.fInicioAnterior().toString());
        metadata.put("fechaFinAnterior", rango.fFinAnterior().toString());
        metadata.put("rangoActualTexto", rango.rangoActualTexto());
        metadata.put("rangoAnteriorTexto", rango.rangoAnteriorTexto());
        metadata.put("esVendedor", ctx.esVendedor());
        metadata.put("rol", ctx.rol());

        // 3. Ejecutar la consulta analítica correspondiente al widget
        Object datos = switch (widget) {
            case BALANCE_DEL_MES -> calcularBalanceDelMes(ctx, rango);
            case VENTAS_HOY_VS_AYER -> calcularVentasComparativas(ctx, rango);
            case TICKET_PROMEDIO -> calcularTicketPromedio(ctx, desde, hasta, diasRango);
            case MARGEN_POR_PRODUCTO -> calcularMargenPorProducto(ctx, desde, hasta);
            case TOP_PRODUCTOS -> calcularTopProductos(ctx, desde, hasta);
            case PRODUCTOS_MAS_REEMBOLSADOS -> calcularProductosMasReembolsados(ctx, desde, hasta);
            case STOCK_BAJO -> calcularStockBajo(ctx);
            case PRODUCTOS_SIN_VENTAS_30_DIAS -> calcularProductosSinVentas30Dias(ctx);
            case VENTAS_POR_VENDEDOR -> calcularVentasPorVendedor(ctx, desde, hasta);
            case PEDIDOS_POR_ESTADO -> calcularPedidosPorEstado(ctx, desde, hasta);
        };

        String tituloDinamico = resolverTituloDinamico(widget, rango);
        return DashboardWidgetResponseDTO.fromWidget(widget, tituloDinamico, datos, metadata);
    }

    /**
     * Obtiene la configuración de widgets del usuario autenticado.
     * Si no existe configuración previa, genera y persiste la predeterminada según su rol.
     */
    @Transactional
    public List<DashboardConfigItemDTO> obtenerConfiguracionUsuario() {
        ContextoUsuario ctx = resolverContextoUsuario();

        if (ctx.tenantId() == null) {
            return listarCatalogoWidgets();
        }

        List<DashboardConfig> configsExistentes = dashboardConfigRepository
                .findByTenantIdAndUsuarioIdOrderByOrdenAsc(ctx.tenantId(), ctx.usuarioId());

        if (configsExistentes.isEmpty()) {
            return inicializarConfiguracionPorDefecto(ctx);
        }

        List<DashboardConfigItemDTO> resultado = new ArrayList<>();
        Set<Widget> yaAgregados = new HashSet<>();

        for (DashboardConfig c : configsExistentes) {
            Widget w = c.getWidget();
            boolean permitido = w.esPermitidoParaRol(ctx.rol());
            yaAgregados.add(w);

            resultado.add(DashboardConfigItemDTO.builder()
                    .widget(w.name())
                    .titulo(w.getTitulo())
                    .descripcion(w.getDescripcion())
                    .tipoVisual(w.getTipoVisual())
                    .orden(c.getOrden())
                    .activo(c.getActivo() && permitido)
                    .permitido(permitido)
                    .configuracionJson(c.getConfiguracionJson())
                    .build());
        }

        // Agregar widgets faltantes que puedan haberse creado posteriormente
        int ordenSiguiente = resultado.size();
        for (Widget w : Widget.values()) {
            if (!yaAgregados.contains(w)) {
                boolean permitido = w.esPermitidoParaRol(ctx.rol());
                resultado.add(DashboardConfigItemDTO.builder()
                        .widget(w.name())
                        .titulo(w.getTitulo())
                        .descripcion(w.getDescripcion())
                        .tipoVisual(w.getTipoVisual())
                        .orden(ordenSiguiente++)
                        .activo(false)
                        .permitido(permitido)
                        .build());
            }
        }

        return resultado;
    }

    /**
     * Guarda y actualiza la lista personalizada de widgets del usuario.
     */
    @Transactional
    public List<DashboardConfigItemDTO> guardarConfiguracionUsuario(List<DashboardConfigItemDTO> items) {
        ContextoUsuario ctx = resolverContextoUsuario();

        if (items == null || items.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La lista de configuración no puede estar vacía.");
        }

        if (ctx.tenantId() == null) {
            return items;
        }

        Tenant tenantRef = tenantRepository.getReferenceById(ctx.tenantId());
        Usuario usuarioRef = usuarioRepository.getReferenceById(ctx.usuarioId());

        dashboardConfigRepository.deleteByTenantIdAndUsuarioId(ctx.tenantId(), ctx.usuarioId());
        dashboardConfigRepository.flush();

        List<DashboardConfig> paraGuardar = new ArrayList<>();
        int ordenIdx = 0;

        for (DashboardConfigItemDTO item : items) {
            Widget w = Widget.fromString(item.getWidget()).orElse(null);
            if (w == null) continue;

            DashboardConfig entity = new DashboardConfig();
            entity.setTenant(tenantRef);
            entity.setUsuario(usuarioRef);
            entity.setWidget(w);
            entity.setOrden(item.getOrden() != null ? item.getOrden() : ordenIdx++);
            entity.setActivo(item.getActivo() != null ? item.getActivo() : true);
            entity.setConfiguracionJson(item.getConfiguracionJson());

            paraGuardar.add(entity);
        }

        dashboardConfigRepository.saveAll(paraGuardar);
        return obtenerConfiguracionUsuario();
    }

    /**
     * Retorna el catálogo completo de widgets disponibles indicando si están permitidos para el rol actual.
     */
    public List<DashboardConfigItemDTO> listarCatalogoWidgets() {
        ContextoUsuario ctx = resolverContextoUsuario();
        List<DashboardConfigItemDTO> catalogo = new ArrayList<>();
        int orden = 0;

        for (Widget w : Widget.values()) {
            catalogo.add(DashboardConfigItemDTO.builder()
                    .widget(w.name())
                    .titulo(w.getTitulo())
                    .descripcion(w.getDescripcion())
                    .tipoVisual(w.getTipoVisual())
                    .orden(orden++)
                    .activo(true)
                    .permitido(w.esPermitidoParaRol(ctx.rol()))
                    .build());
        }
        return catalogo;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // IMPLEMENTACIONES ANALÍTICAS DE LOS 10 WIDGETS
    // ──────────────────────────────────────────────────────────────────────────

    public record RangoComparativo(
            LocalDate fInicioActual,
            LocalDate fFinActual,
            LocalDate fInicioAnterior,
            LocalDate fFinAnterior,
            LocalDateTime desdeActual,
            LocalDateTime hastaActual,
            LocalDateTime desdeAnterior,
            LocalDateTime hastaAnterior,
            long diasRango,
            String escala,
            String etiquetaActual,
            String etiquetaAnterior,
            String etiquetaPeriodo,
            String etiquetaComparacion,
            String tituloVentas,
            String tituloBalance,
            String rangoActualTexto,
            String rangoAnteriorTexto
    ) {}

    public RangoComparativo resolverRangoComparativo(LocalDate fInicio, LocalDate fFin) {
        long diasRango = ChronoUnit.DAYS.between(fInicio, fFin) + 1;
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM");
        DateTimeFormatter dtfLargo = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        LocalDate fInicioActual = fInicio;
        LocalDate fFinActual = fFin;
        LocalDate fInicioAnterior;
        LocalDate fFinAnterior;

        String escala;
        String etiquetaActual;
        String etiquetaAnterior;
        String etiquetaPeriodo;
        String etiquetaComparacion;
        String tituloVentas;
        String tituloBalance;

        if (diasRango == 1) {
            escala = "HOY";
            fInicioAnterior = fInicio.minusDays(1);
            fFinAnterior = fFin.minusDays(1);
            etiquetaActual = "Hoy (" + fInicio.format(dtf) + ")";
            etiquetaAnterior = "Ayer (" + fInicioAnterior.format(dtf) + ")";
            etiquetaPeriodo = "Hoy";
            etiquetaComparacion = "vs ayer (" + fInicioAnterior.format(dtf) + ")";
            tituloVentas = "Ventas: Hoy vs Ayer";
            tituloBalance = "Balance (Hoy)";
        } else if (diasRango == 7) {
            escala = "7_DIAS";
            fInicioAnterior = fInicio.minusDays(7);
            fFinAnterior = fFin.minusDays(7);
            etiquetaActual = "Últimos 7 días (" + fInicio.format(dtf) + " - " + fFin.format(dtf) + ")";
            etiquetaAnterior = "7 días anteriores (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            etiquetaPeriodo = "Últimos 7 días";
            etiquetaComparacion = "vs 7 días anteriores (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            tituloVentas = "Ventas: Últimos 7 días vs 7 días anteriores";
            tituloBalance = "Balance (Últimos 7 días)";
        } else if (fInicio.getDayOfMonth() == 1 && fInicio.getMonth() == fFin.getMonth() && fInicio.getYear() == fFin.getYear()) {
            escala = "MES";
            fInicioAnterior = fInicio.minusMonths(1);
            fFinAnterior = fInicioAnterior.plusDays(diasRango - 1);
            etiquetaActual = "Este mes (" + fInicio.format(dtf) + " - " + fFin.format(dtf) + ")";
            etiquetaAnterior = "Mes anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            etiquetaPeriodo = "Este mes";
            etiquetaComparacion = "vs mes anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            tituloVentas = "Ventas: Este mes vs Mes anterior";
            tituloBalance = "Balance (Este Mes)";
        } else if (diasRango >= 28 && diasRango <= 31) {
            escala = "MES";
            fInicioAnterior = fInicio.minusDays(diasRango);
            fFinAnterior = fFin.minusDays(diasRango);
            etiquetaActual = "Este mes (" + fInicio.format(dtf) + " - " + fFin.format(dtf) + ")";
            etiquetaAnterior = "Mes anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            etiquetaPeriodo = "Este mes";
            etiquetaComparacion = "vs mes anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            tituloVentas = "Ventas: Este mes vs Mes anterior";
            tituloBalance = "Balance (Este Mes)";
        } else {
            escala = "CUSTOM";
            fInicioAnterior = fInicio.minusDays(diasRango);
            fFinAnterior = fFin.minusDays(diasRango);
            etiquetaActual = "Período actual (" + fInicio.format(dtf) + " - " + fFin.format(dtf) + ")";
            etiquetaAnterior = "Período anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            etiquetaPeriodo = diasRango + " días";
            etiquetaComparacion = "vs período anterior (" + fInicioAnterior.format(dtf) + " - " + fFinAnterior.format(dtf) + ")";
            tituloVentas = "Ventas vs Período Anterior (" + diasRango + " días)";
            tituloBalance = "Balance (" + diasRango + " días)";
        }

        LocalDateTime desdeActual = fInicioActual.atStartOfDay();
        LocalDateTime hastaActual = fFinActual.atTime(LocalTime.MAX);
        LocalDateTime desdeAnterior = fInicioAnterior.atStartOfDay();
        LocalDateTime hastaAnterior = fFinAnterior.atTime(LocalTime.MAX);

        String rangoActualTexto = fInicioActual.format(dtfLargo) + (diasRango > 1 ? " - " + fFinActual.format(dtfLargo) : "");
        String rangoAnteriorTexto = fInicioAnterior.format(dtfLargo) + (diasRango > 1 ? " - " + fFinAnterior.format(dtfLargo) : "");

        return new RangoComparativo(
                fInicioActual, fFinActual, fInicioAnterior, fFinAnterior,
                desdeActual, hastaActual, desdeAnterior, hastaAnterior,
                diasRango, escala, etiquetaActual, etiquetaAnterior,
                etiquetaPeriodo, etiquetaComparacion, tituloVentas, tituloBalance,
                rangoActualTexto, rangoAnteriorTexto
        );
    }

    private String resolverTituloDinamico(Widget widget, RangoComparativo rango) {
        if (widget == Widget.BALANCE_DEL_MES) {
            return rango.tituloBalance();
        }
        if (widget == Widget.VENTAS_HOY_VS_AYER) {
            return rango.tituloVentas();
        }
        return widget.getTitulo();
    }

    /**
     * 1. BALANCE DEL PERÍODO: Facturación neta, costos, reembolsos y margen del período con comparativa.
     */
    private Map<String, Object> calcularBalanceDelMes(ContextoUsuario ctx, RangoComparativo rango) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(rango.desdeActual()))
                .addValue("hasta", Timestamp.valueOf(rango.hastaActual()));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        // Ventas y pedidos completados
        String sqlVentas = "SELECT COALESCE(SUM(p.total), 0) AS total_ventas, COUNT(p.id) AS cantidad_pedidos " +
                "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor;
        Map<String, Object> resVentas = jdbcTemplate.queryForMap(sqlVentas, params);
        BigDecimal totalVentas = (BigDecimal) resVentas.get("total_ventas");
        long cantidadPedidos = ((Number) resVentas.get("cantidad_pedidos")).longValue();

        // Reembolsos / cancelaciones
        String sqlReembolsos = "SELECT COALESCE(SUM(p.total), 0) AS total_reembolsos, COUNT(p.id) AS cantidad_reembolsos " +
                "FROM pedido p WHERE p.estado IN ('REEMBOLSADO', 'CANCELADO', 'CANCELADO_EXPIRADO') " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor;
        Map<String, Object> resReembolsos = jdbcTemplate.queryForMap(sqlReembolsos, params);
        BigDecimal totalReembolsos = (BigDecimal) resReembolsos.get("total_reembolsos");
        long cantidadReembolsos = ((Number) resReembolsos.get("cantidad_reembolsos")).longValue();

        // Costos consolidados
        String sqlCostos = "SELECT COALESCE(SUM(pd.costo_unitario_snapshot * pd.cantidad), 0) AS total_costos " +
                "FROM pedido_detalle pd JOIN pedido p ON pd.pedido_id = p.id " +
                "WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor;
        BigDecimal totalCostos = jdbcTemplate.queryForObject(sqlCostos, params, BigDecimal.class);
        if (totalCostos == null) totalCostos = BigDecimal.ZERO;

        // Comparativa contra período anterior de exactamente la misma duración
        MapSqlParameterSource paramsAnt = new MapSqlParameterSource()
                .addValue("desdeAnt", Timestamp.valueOf(rango.desdeAnterior()))
                .addValue("hastaAnt", Timestamp.valueOf(rango.hastaAnterior()));
        if (ctx.tenantId() != null) {
            paramsAnt.addValue("tenantId", ctx.tenantId());
        }
        if (ctx.esVendedor()) {
            paramsAnt.addValue("usuarioId", ctx.usuarioId());
        }

        String sqlVentasAnt = "SELECT COALESCE(SUM(p.total), 0) AS total_ventas_ant " +
                "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desdeAnt AND p.created_at <= :hastaAnt" + filtroVendedor;
        BigDecimal ventasAnterior = jdbcTemplate.queryForObject(sqlVentasAnt, paramsAnt, BigDecimal.class);
        if (ventasAnterior == null) ventasAnterior = BigDecimal.ZERO;

        BigDecimal gananciaBruta = totalVentas.subtract(totalCostos);
        double margenPct = totalVentas.compareTo(BigDecimal.ZERO) > 0
                ? gananciaBruta.multiply(BigDecimal.valueOf(100)).divide(totalVentas, 2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;

        double variacionVentasPct = ventasAnterior.compareTo(BigDecimal.ZERO) > 0
                ? totalVentas.subtract(ventasAnterior).multiply(BigDecimal.valueOf(100)).divide(ventasAnterior, 2, RoundingMode.HALF_UP).doubleValue()
                : (totalVentas.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0);

        Map<String, Object> data = new HashMap<>();
        data.put("totalVentas", totalVentas);
        data.put("cantidadPedidos", cantidadPedidos);
        data.put("totalCostos", totalCostos);
        data.put("totalReembolsos", totalReembolsos);
        data.put("cantidadReembolsos", cantidadReembolsos);
        data.put("gananciaBruta", gananciaBruta);
        data.put("margenPorcentaje", margenPct);
        data.put("ventasPeriodoAnterior", ventasAnterior);
        data.put("variacionPorcentaje", variacionVentasPct);
        data.put("escala", rango.escala());
        data.put("etiquetaPeriodo", rango.etiquetaPeriodo());
        data.put("etiquetaComparacion", rango.etiquetaComparacion());
        data.put("diasRango", rango.diasRango());
        data.put("fechaInicioActual", rango.fInicioActual().toString());
        data.put("fechaFinActual", rango.fFinActual().toString());
        data.put("fechaInicioAnterior", rango.fInicioAnterior().toString());
        data.put("fechaFinAnterior", rango.fFinAnterior().toString());
        data.put("rangoActualTexto", rango.rangoActualTexto());
        data.put("rangoAnteriorTexto", rango.rangoAnteriorTexto());
        return data;
    }

    /**
     * 2. VENTAS COMPARATIVAS: Período elegido vs período inmediatamente anterior de exactamente igual tamaño.
     */
    private Map<String, Object> calcularVentasComparativas(ContextoUsuario ctx, RangoComparativo rango) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(rango.desdeActual()))
                .addValue("hasta", Timestamp.valueOf(rango.hastaActual()));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        MapSqlParameterSource paramsAnt = new MapSqlParameterSource()
                .addValue("desdeAnt", Timestamp.valueOf(rango.desdeAnterior()))
                .addValue("hastaAnt", Timestamp.valueOf(rango.hastaAnterior()));
        if (ctx.tenantId() != null) {
            paramsAnt.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
            paramsAnt.addValue("usuarioId", ctx.usuarioId());
        }

        // 1. Totales período actual
        String sqlActual = "SELECT COALESCE(SUM(p.total), 0) AS ventas_actual, COUNT(p.id) AS pedidos_actual " +
                "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor;
        Map<String, Object> resActual = jdbcTemplate.queryForMap(sqlActual, params);
        BigDecimal ventasActual = (BigDecimal) resActual.get("ventas_actual");
        long pedidosActual = ((Number) resActual.get("pedidos_actual")).longValue();

        // 2. Totales período anterior
        String sqlAnterior = "SELECT COALESCE(SUM(p.total), 0) AS ventas_ant, COUNT(p.id) AS pedidos_ant " +
                "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desdeAnt AND p.created_at <= :hastaAnt" + filtroVendedor;
        Map<String, Object> resAnterior = jdbcTemplate.queryForMap(sqlAnterior, paramsAnt);
        BigDecimal ventasAnterior = (BigDecimal) resAnterior.get("ventas_ant");
        long pedidosAnterior = ((Number) resAnterior.get("pedidos_ant")).longValue();

        double variacionVentas = ventasAnterior.compareTo(BigDecimal.ZERO) > 0
                ? ventasActual.subtract(ventasAnterior).multiply(BigDecimal.valueOf(100)).divide(ventasAnterior, 2, RoundingMode.HALF_UP).doubleValue()
                : (ventasActual.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0);

        double variacionPedidos = pedidosAnterior > 0
                ? ((pedidosActual - pedidosAnterior) * 100.0) / pedidosAnterior
                : (pedidosActual > 0 ? 100.0 : 0.0);

        List<String> labels = new ArrayList<>();
        List<BigDecimal> seriesActual = new ArrayList<>();
        List<BigDecimal> seriesAnterior = new ArrayList<>();

        if (rango.diasRango() == 1) {
            // Hoy vs Ayer (24 horas)
            String sqlHorasActual = "SELECT EXTRACT(HOUR FROM p.created_at) AS hora, COALESCE(SUM(p.total), 0) AS total " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                    " GROUP BY EXTRACT(HOUR FROM p.created_at) ORDER BY hora";

            String sqlHorasAnt = "SELECT EXTRACT(HOUR FROM p.created_at) AS hora, COALESCE(SUM(p.total), 0) AS total " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desdeAnt AND p.created_at <= :hastaAnt" + filtroVendedor +
                    " GROUP BY EXTRACT(HOUR FROM p.created_at) ORDER BY hora";

            Map<Integer, BigDecimal> horasActualMap = new HashMap<>();
            jdbcTemplate.query(sqlHorasActual, params, rs -> {
                horasActualMap.put(rs.getInt("hora"), rs.getBigDecimal("total"));
            });

            Map<Integer, BigDecimal> horasAntMap = new HashMap<>();
            jdbcTemplate.query(sqlHorasAnt, paramsAnt, rs -> {
                horasAntMap.put(rs.getInt("hora"), rs.getBigDecimal("total"));
            });

            for (int h = 0; h < 24; h++) {
                labels.add(String.format("%02d:00", h));
                seriesActual.add(horasActualMap.getOrDefault(h, BigDecimal.ZERO));
                seriesAnterior.add(horasAntMap.getOrDefault(h, BigDecimal.ZERO));
            }
        } else {
            // Comparación día a día para 7 días, mes o período personalizado
            String sqlDiasActual = "SELECT CAST(p.created_at AS DATE) AS dia, COALESCE(SUM(p.total), 0) AS total " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                    " GROUP BY CAST(p.created_at AS DATE) ORDER BY dia";

            String sqlDiasAnt = "SELECT CAST(p.created_at AS DATE) AS dia, COALESCE(SUM(p.total), 0) AS total " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desdeAnt AND p.created_at <= :hastaAnt" + filtroVendedor +
                    " GROUP BY CAST(p.created_at AS DATE) ORDER BY dia";

            Map<LocalDate, BigDecimal> diasActualMap = new HashMap<>();
            jdbcTemplate.query(sqlDiasActual, params, rs -> {
                diasActualMap.put(rs.getDate("dia").toLocalDate(), rs.getBigDecimal("total"));
            });

            Map<LocalDate, BigDecimal> diasAntMap = new HashMap<>();
            jdbcTemplate.query(sqlDiasAnt, paramsAnt, rs -> {
                diasAntMap.put(rs.getDate("dia").toLocalDate(), rs.getBigDecimal("total"));
            });

            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM");

            for (int i = 0; i < rango.diasRango(); i++) {
                LocalDate dActual = rango.fInicioActual().plusDays(i);
                LocalDate dAnt = rango.fInicioAnterior().plusDays(i);

                if (rango.diasRango() == 7) {
                    String diaSemana = switch (dActual.getDayOfWeek()) {
                        case MONDAY -> "Lun";
                        case TUESDAY -> "Mar";
                        case WEDNESDAY -> "Mié";
                        case THURSDAY -> "Jue";
                        case FRIDAY -> "Vie";
                        case SATURDAY -> "Sáb";
                        case SUNDAY -> "Dom";
                    };
                    labels.add(diaSemana + " (" + dActual.format(dtf) + ")");
                } else if (rango.diasRango() <= 31) {
                    labels.add("Día " + (i + 1) + " (" + dActual.format(dtf) + ")");
                } else {
                    labels.add(dActual.format(dtf));
                }

                seriesActual.add(diasActualMap.getOrDefault(dActual, BigDecimal.ZERO));
                seriesAnterior.add(diasAntMap.getOrDefault(dAnt, BigDecimal.ZERO));
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("ventasActual", ventasActual);
        data.put("pedidosActual", pedidosActual);
        data.put("ventasAnterior", ventasAnterior);
        data.put("pedidosAnterior", pedidosAnterior);
        data.put("variacionVentasPorcentaje", variacionVentas);
        data.put("variacionPedidosPorcentaje", variacionPedidos);
        data.put("etiquetaActual", rango.etiquetaActual());
        data.put("etiquetaAnterior", rango.etiquetaAnterior());
        data.put("escala", rango.escala());
        data.put("diasRango", rango.diasRango());
        data.put("fechaInicioActual", rango.fInicioActual().toString());
        data.put("fechaFinActual", rango.fFinActual().toString());
        data.put("fechaInicioAnterior", rango.fInicioAnterior().toString());
        data.put("fechaFinAnterior", rango.fFinAnterior().toString());
        data.put("rangoActualTexto", rango.rangoActualTexto());
        data.put("rangoAnteriorTexto", rango.rangoAnteriorTexto());
        data.put("labels", labels);
        data.put("seriesActual", seriesActual);
        data.put("seriesAnterior", seriesAnterior);
        // Compatibilidad hacia atrás
        data.put("ventasHoy", ventasActual);
        data.put("pedidosHoy", pedidosActual);
        data.put("ventasAyer", ventasAnterior);
        data.put("pedidosAyer", pedidosAnterior);
        data.put("seriesHoy", seriesActual);
        data.put("seriesAyer", seriesAnterior);
        return data;
    }

    /**
     * 3. TICKET PROMEDIO: Monto medio por pedido y tendencia cronológica.
     */
    private Map<String, Object> calcularTicketPromedio(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta, long diasRango) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        String sql = "SELECT COALESCE(SUM(p.total), 0) AS total_ventas, COUNT(p.id) AS cantidad_pedidos, " +
                "COALESCE(MIN(p.total), 0) AS pedido_min, COALESCE(MAX(p.total), 0) AS pedido_max " +
                "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor;

        Map<String, Object> res = jdbcTemplate.queryForMap(sql, params);
        BigDecimal totalVentas = (BigDecimal) res.get("total_ventas");
        long cantidadPedidos = ((Number) res.get("cantidad_pedidos")).longValue();
        BigDecimal pedidoMin = (BigDecimal) res.get("pedido_min");
        BigDecimal pedidoMax = (BigDecimal) res.get("pedido_max");

        BigDecimal ticketPromedio = cantidadPedidos > 0
                ? totalVentas.divide(BigDecimal.valueOf(cantidadPedidos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<String> labels = new ArrayList<>();
        List<BigDecimal> valores = new ArrayList<>();

        if (diasRango == 1) {
            String sqlHoras = "SELECT EXTRACT(HOUR FROM p.created_at) AS hora, " +
                    "COALESCE(SUM(p.total), 0) AS ventas_h, COUNT(p.id) AS pedidos_h " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                    " GROUP BY EXTRACT(HOUR FROM p.created_at) ORDER BY hora";

            Map<Integer, BigDecimal> avgHoraMap = new HashMap<>();
            jdbcTemplate.query(sqlHoras, params, rs -> {
                int h = rs.getInt("hora");
                BigDecimal v = rs.getBigDecimal("ventas_h");
                long p = rs.getLong("pedidos_h");
                avgHoraMap.put(h, p > 0 ? v.divide(BigDecimal.valueOf(p), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
            });

            for (int h = 0; h < 24; h++) {
                labels.add(String.format("%02d:00", h));
                valores.add(avgHoraMap.getOrDefault(h, BigDecimal.ZERO));
            }
        } else {
            String sqlDiario = "SELECT CAST(p.created_at AS DATE) AS dia, " +
                    "COALESCE(SUM(p.total), 0) AS ventas_dia, COUNT(p.id) AS pedidos_dia " +
                    "FROM pedido p WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                    "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                    " GROUP BY CAST(p.created_at AS DATE) ORDER BY dia ASC";

            jdbcTemplate.query(sqlDiario, params, rs -> {
                String dia = rs.getString("dia");
                BigDecimal vDia = rs.getBigDecimal("ventas_dia");
                long pDia = rs.getLong("pedidos_dia");
                BigDecimal avg = pDia > 0 ? vDia.divide(BigDecimal.valueOf(pDia), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                labels.add(dia);
                valores.add(avg);
            });
        }

        Map<String, Object> data = new HashMap<>();
        data.put("ticketPromedio", ticketPromedio);
        data.put("totalVentas", totalVentas);
        data.put("cantidadPedidos", cantidadPedidos);
        data.put("pedidoMinimo", pedidoMin);
        data.put("pedidoMaximo", pedidoMax);
        data.put("labels", labels);
        data.put("valores", valores);
        return data;
    }

    /**
     * 4. MARGEN POR PRODUCTO: Gráfico de barras con ingresos, costos y ganancia neta.
     */
    private Map<String, Object> calcularMargenPorProducto(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        String sql = "SELECT pr.id AS producto_id, pr.nombre AS producto_nombre, " +
                "COALESCE(SUM(pd.subtotal), 0) AS ingresos, " +
                "COALESCE(SUM(pd.costo_unitario_snapshot * pd.cantidad), 0) AS costos, " +
                "(COALESCE(SUM(pd.subtotal), 0) - COALESCE(SUM(pd.costo_unitario_snapshot * pd.cantidad), 0)) AS ganancia_bruta, " +
                "CASE WHEN COALESCE(SUM(pd.subtotal), 0) > 0 THEN " +
                "  ROUND(((COALESCE(SUM(pd.subtotal), 0) - COALESCE(SUM(pd.costo_unitario_snapshot * pd.cantidad), 0)) / SUM(pd.subtotal)) * 100, 2) " +
                "  ELSE 0.00 END AS margen_pct " +
                "FROM pedido_detalle pd " +
                "JOIN pedido p ON pd.pedido_id = p.id " +
                "JOIN producto pr ON pd.producto_id = pr.id " +
                "WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                " GROUP BY pr.id, pr.nombre ORDER BY ganancia_bruta DESC LIMIT 10";

        List<String> labels = new ArrayList<>();
        List<BigDecimal> ingresosList = new ArrayList<>();
        List<BigDecimal> costosList = new ArrayList<>();
        List<BigDecimal> gananciasList = new ArrayList<>();
        List<Double> margenesPct = new ArrayList<>();
        List<Map<String, Object>> tabla = new ArrayList<>();

        jdbcTemplate.query(sql, params, rs -> {
            String nombre = rs.getString("producto_nombre");
            BigDecimal ingresos = rs.getBigDecimal("ingresos");
            BigDecimal costos = rs.getBigDecimal("costos");
            BigDecimal ganancia = rs.getBigDecimal("ganancia_bruta");
            double margen = rs.getDouble("margen_pct");

            labels.add(nombre);
            ingresosList.add(ingresos);
            costosList.add(costos);
            gananciasList.add(ganancia);
            margenesPct.add(margen);

            Map<String, Object> row = new HashMap<>();
            row.put("producto", nombre);
            row.put("ingresos", ingresos);
            row.put("costos", costos);
            row.put("ganancia", ganancia);
            row.put("margenPorcentaje", margen);
            tabla.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("labels", labels);
        data.put("ingresos", ingresosList);
        data.put("costos", costosList);
        data.put("ganancias", gananciasList);
        data.put("margenesPorcentaje", margenesPct);
        data.put("items", tabla);
        return data;
    }

    /**
     * 5. TOP PRODUCTOS: Ranking de los artículos más vendidos.
     */
    private Map<String, Object> calcularTopProductos(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        String sql = "SELECT pr.id AS producto_id, pr.nombre AS producto_nombre, " +
                "COALESCE(SUM(pd.cantidad), 0) AS unidades, " +
                "COALESCE(SUM(pd.subtotal), 0) AS total_facturado " +
                "FROM pedido_detalle pd " +
                "JOIN pedido p ON pd.pedido_id = p.id " +
                "JOIN producto pr ON pd.producto_id = pr.id " +
                "WHERE p.estado = 'COMPLETADO' " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                " GROUP BY pr.id, pr.nombre ORDER BY total_facturado DESC LIMIT 10";

        List<String> labels = new ArrayList<>();
        List<Long> unidades = new ArrayList<>();
        List<BigDecimal> totales = new ArrayList<>();
        List<Map<String, Object>> items = new ArrayList<>();

        jdbcTemplate.query(sql, params, rs -> {
            String nombre = rs.getString("producto_nombre");
            long qty = rs.getLong("unidades");
            BigDecimal facturado = rs.getBigDecimal("total_facturado");

            labels.add(nombre);
            unidades.add(qty);
            totales.add(facturado);

            Map<String, Object> row = new HashMap<>();
            row.put("producto", nombre);
            row.put("unidades", qty);
            row.put("total", facturado);
            items.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("labels", labels);
        data.put("unidades", unidades);
        data.put("totales", totales);
        data.put("items", items);
        return data;
    }

    /**
     * 6. PRODUCTOS CON MÁS REEMBOLSOS: Detección de artículos con devoluciones y cancelaciones.
     */
    private Map<String, Object> calcularProductosMasReembolsados(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        String sql = "SELECT pr.id AS producto_id, pr.nombre AS producto_nombre, " +
                "COUNT(DISTINCT p.id) AS pedidos_afectados, " +
                "COALESCE(SUM(pd.cantidad), 0) AS unidades_devueltas, " +
                "COALESCE(SUM(pd.subtotal), 0) AS monto_reembolsado " +
                "FROM pedido_detalle pd " +
                "JOIN pedido p ON pd.pedido_id = p.id " +
                "JOIN producto pr ON pd.producto_id = pr.id " +
                "WHERE p.estado IN ('REEMBOLSADO', 'CANCELADO', 'CANCELADO_EXPIRADO') " + filtroTenant +
                "AND p.created_at >= :desde AND p.created_at <= :hasta" + filtroVendedor +
                " GROUP BY pr.id, pr.nombre ORDER BY monto_reembolsado DESC, unidades_devueltas DESC LIMIT 10";

        List<Map<String, Object>> items = new ArrayList<>();
        jdbcTemplate.query(sql, params, rs -> {
            Map<String, Object> row = new HashMap<>();
            row.put("productoId", rs.getString("producto_id"));
            row.put("producto", rs.getString("producto_nombre"));
            row.put("pedidosAfectados", rs.getLong("pedidos_afectados"));
            row.put("unidadesDevueltas", rs.getLong("unidades_devueltas"));
            row.put("montoReembolsado", rs.getBigDecimal("monto_reembolsado"));
            items.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("totalProductosAfectados", items.size());
        data.put("items", items);
        return data;
    }

    /**
     * 7. STOCK BAJO: Variantes en alerta de reabastecimiento o agotadas.
     */
    private Map<String, Object> calcularStockBajo(ContextoUsuario ctx) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " WHERE ss.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String sql = "SELECT pr.nombre AS producto_nombre, vp.nombre_variante, vp.sku, s.nombre AS sucursal_nombre, " +
                "ss.stock_fisico, ss.stock_reservado, (ss.stock_fisico - ss.stock_reservado) AS stock_disponible, " +
                "ss.stock_minimo, " +
                "CASE WHEN (ss.stock_fisico - ss.stock_reservado) <= 0 THEN 'AGOTADO' " +
                "     WHEN (ss.stock_fisico - ss.stock_reservado) <= (ss.stock_minimo / 2) THEN 'CRITICO' " +
                "     ELSE 'BAJO' END AS nivel_alerta " +
                "FROM stock_sucursal ss " +
                "JOIN variante_producto vp ON ss.variante_producto_id = vp.id " +
                "JOIN producto pr ON vp.producto_id = pr.id " +
                "JOIN sucursal s ON ss.sucursal_id = s.id " +
                filtroTenant +
                (filtroTenant.isEmpty() ? " WHERE " : " AND ") +
                "(ss.stock_fisico - ss.stock_reservado) <= ss.stock_minimo " +
                "AND pr.activo = TRUE AND vp.activo = TRUE " +
                "ORDER BY stock_disponible ASC, ss.stock_minimo DESC LIMIT 15";

        List<Map<String, Object>> items = new ArrayList<>();
        jdbcTemplate.query(sql, params, rs -> {
            Map<String, Object> row = new HashMap<>();
            row.put("producto", rs.getString("producto_nombre"));
            row.put("variante", rs.getString("nombre_variante"));
            row.put("sku", rs.getString("sku"));
            row.put("sucursal", rs.getString("sucursal_nombre"));
            row.put("stockFisico", rs.getInt("stock_fisico"));
            row.put("stockReservado", rs.getInt("stock_reservado"));
            row.put("stockDisponible", rs.getInt("stock_disponible"));
            row.put("stockMinimo", rs.getInt("stock_minimo"));
            row.put("nivelAlerta", rs.getString("nivel_alerta"));
            items.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("alertasTotales", items.size());
        data.put("items", items);
        return data;
    }

    /**
     * 8. PRODUCTOS SIN VENTAS (30 DÍAS): Inventario inmovilizado (Dead Stock).
     */
    private Map<String, Object> calcularProductosSinVentas30Dias(ContextoUsuario ctx) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String filtroTenantPr = "";
        String filtroTenantP = "";
        if (ctx.tenantId() != null) {
            filtroTenantPr = " AND pr.tenant_id = :tenantId ";
            filtroTenantP = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String sql = "SELECT pr.id AS producto_id, pr.nombre AS producto_nombre, pr.created_at AS fecha_creacion, " +
                "COALESCE(SUM(ss.stock_fisico - ss.stock_reservado), 0) AS stock_inmovilizado, " +
                "COALESCE(MAX(vp.precio), 0) AS precio_referencia " +
                "FROM producto pr " +
                "LEFT JOIN variante_producto vp ON pr.id = vp.producto_id AND vp.activo = TRUE " +
                "LEFT JOIN stock_sucursal ss ON vp.id = ss.variante_producto_id " +
                "WHERE pr.activo = TRUE " + filtroTenantPr +
                "AND pr.id NOT IN ( " +
                "  SELECT DISTINCT pd.producto_id FROM pedido_detalle pd " +
                "  JOIN pedido p ON pd.pedido_id = p.id " +
                "  WHERE p.estado = 'COMPLETADO' " + filtroTenantP +
                "  AND p.created_at >= (NOW() - INTERVAL '30 days') " +
                "  AND pd.producto_id IS NOT NULL " +
                ") " +
                "GROUP BY pr.id, pr.nombre, pr.created_at " +
                "ORDER BY stock_inmovilizado DESC, pr.created_at ASC LIMIT 15";

        List<Map<String, Object>> items = new ArrayList<>();
        jdbcTemplate.query(sql, params, rs -> {
            Map<String, Object> row = new HashMap<>();
            row.put("productoId", rs.getString("producto_id"));
            row.put("producto", rs.getString("producto_nombre"));
            row.put("fechaCreacion", rs.getString("fecha_creacion"));
            row.put("stockInmovilizado", rs.getInt("stock_inmovilizado"));
            row.put("precioReferencia", rs.getBigDecimal("precio_referencia"));
            items.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("totalProductosInactivos", items.size());
        data.put("items", items);
        return data;
    }

    /**
     * 9. VENTAS POR VENDEDOR: Rendimiento consolidado del equipo comercial.
     */
    private Map<String, Object> calcularVentasPorVendedor(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenantP = "";
        String filtroTenantU = "";
        if (ctx.tenantId() != null) {
            filtroTenantP = " AND p.tenant_id = :tenantId ";
            filtroTenantU = " AND u.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String sql = "SELECT u.id AS vendedor_id, u.nombre_completo AS vendedor_nombre, u.email AS vendedor_email, " +
                "COUNT(p.id) AS cantidad_pedidos, " +
                "COALESCE(SUM(p.total), 0) AS total_ventas, " +
                "CASE WHEN COUNT(p.id) > 0 THEN ROUND(COALESCE(SUM(p.total), 0) / COUNT(p.id), 2) ELSE 0.00 END AS ticket_promedio " +
                "FROM usuario u " +
                "LEFT JOIN pedido p ON u.id = p.vendedor_id " + filtroTenantP +
                "  AND p.estado = 'COMPLETADO' AND p.created_at >= :desde AND p.created_at <= :hasta " +
                "WHERE u.activo = TRUE " + filtroTenantU +
                "GROUP BY u.id, u.nombre_completo, u.email " +
                "ORDER BY total_ventas DESC, cantidad_pedidos DESC";

        List<String> labels = new ArrayList<>();
        List<BigDecimal> ventas = new ArrayList<>();
        List<Long> pedidos = new ArrayList<>();
        List<Map<String, Object>> items = new ArrayList<>();

        jdbcTemplate.query(sql, params, rs -> {
            String nombre = rs.getString("vendedor_nombre");
            BigDecimal tot = rs.getBigDecimal("total_ventas");
            long ped = rs.getLong("cantidad_pedidos");
            BigDecimal avg = rs.getBigDecimal("ticket_promedio");

            labels.add(nombre);
            ventas.add(tot);
            pedidos.add(ped);

            Map<String, Object> row = new HashMap<>();
            row.put("vendedorId", rs.getString("vendedor_id"));
            row.put("nombre", nombre);
            row.put("email", rs.getString("vendedor_email"));
            row.put("totalVentas", tot);
            row.put("cantidadPedidos", ped);
            row.put("ticketPromedio", avg);
            items.add(row);
        });

        Map<String, Object> data = new HashMap<>();
        data.put("labels", labels);
        data.put("ventas", ventas);
        data.put("pedidos", pedidos);
        data.put("items", items);
        return data;
    }

    /**
     * 10. PEDIDOS POR ESTADO: Gráfico tipo dona con cantidades y facturación por estado.
     */
    private Map<String, Object> calcularPedidosPorEstado(ContextoUsuario ctx, LocalDateTime desde, LocalDateTime hasta) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("desde", Timestamp.valueOf(desde))
                .addValue("hasta", Timestamp.valueOf(hasta));

        String filtroTenant = "";
        if (ctx.tenantId() != null) {
            filtroTenant = " AND p.tenant_id = :tenantId ";
            params.addValue("tenantId", ctx.tenantId());
        }

        String filtroVendedor = "";
        if (ctx.esVendedor()) {
            filtroVendedor = " AND p.vendedor_id = :usuarioId ";
            params.addValue("usuarioId", ctx.usuarioId());
        }

        String sql = "SELECT p.estado, COUNT(p.id) AS cantidad, COALESCE(SUM(p.total), 0) AS total_monto " +
                "FROM pedido p WHERE p.created_at >= :desde AND p.created_at <= :hasta " + filtroTenant + filtroVendedor +
                " GROUP BY p.estado ORDER BY cantidad DESC";

        List<String> labels = new ArrayList<>();
        List<Long> cantidades = new ArrayList<>();
        List<BigDecimal> montos = new ArrayList<>();
        List<Map<String, Object>> items = new ArrayList<>();
        long sumaTotalPedidos = 0;

        List<Map<String, Object>> rawRows = jdbcTemplate.query(sql, params, (rs, rowNum) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("estado", rs.getString("estado"));
            m.put("cantidad", rs.getLong("cantidad"));
            m.put("totalMonto", rs.getBigDecimal("total_monto"));
            return m;
        });

        for (Map<String, Object> r : rawRows) {
            sumaTotalPedidos += (long) r.get("cantidad");
        }

        for (Map<String, Object> r : rawRows) {
            String estado = (String) r.get("estado");
            long qty = (long) r.get("cantidad");
            BigDecimal monto = (BigDecimal) r.get("totalMonto");
            double pct = sumaTotalPedidos > 0 ? (qty * 100.0) / sumaTotalPedidos : 0.0;

            labels.add(estado);
            cantidades.add(qty);
            montos.add(monto);

            Map<String, Object> row = new HashMap<>();
            row.put("estado", estado);
            row.put("cantidad", qty);
            row.put("totalMonto", monto);
            row.put("porcentaje", Math.round(pct * 10.0) / 10.0);
            items.add(row);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("totalPedidos", sumaTotalPedidos);
        data.put("labels", labels);
        data.put("cantidades", cantidades);
        data.put("montos", montos);
        data.put("items", items);
        return data;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // MÉTODOS AUXILIARES Y GESTIÓN DE CONFIGURACIÓN
    // ──────────────────────────────────────────────────────────────────────────

    private List<DashboardConfigItemDTO> inicializarConfiguracionPorDefecto(ContextoUsuario ctx) {
        Tenant tenantRef = tenantRepository.getReferenceById(ctx.tenantId());
        Usuario usuarioRef = usuarioRepository.getReferenceById(ctx.usuarioId());

        List<Widget> defaults;
        if (ctx.esVendedor()) {
            defaults = List.of(
                    Widget.BALANCE_DEL_MES,
                    Widget.VENTAS_HOY_VS_AYER,
                    Widget.TICKET_PROMEDIO,
                    Widget.PEDIDOS_POR_ESTADO,
                    Widget.TOP_PRODUCTOS,
                    Widget.STOCK_BAJO,
                    Widget.PRODUCTOS_MAS_REEMBOLSADOS
            );
        } else {
            defaults = List.of(
                    Widget.BALANCE_DEL_MES,
                    Widget.VENTAS_HOY_VS_AYER,
                    Widget.TICKET_PROMEDIO,
                    Widget.PEDIDOS_POR_ESTADO,
                    Widget.TOP_PRODUCTOS,
                    Widget.MARGEN_POR_PRODUCTO,
                    Widget.VENTAS_POR_VENDEDOR,
                    Widget.STOCK_BAJO,
                    Widget.PRODUCTOS_MAS_REEMBOLSADOS,
                    Widget.PRODUCTOS_SIN_VENTAS_30_DIAS
            );
        }

        List<DashboardConfig> paraGuardar = new ArrayList<>();
        int orden = 0;
        for (Widget w : defaults) {
            DashboardConfig entity = new DashboardConfig();
            entity.setTenant(tenantRef);
            entity.setUsuario(usuarioRef);
            entity.setWidget(w);
            entity.setOrden(orden++);
            entity.setActivo(true);
            paraGuardar.add(entity);
        }

        dashboardConfigRepository.saveAll(paraGuardar);

        List<DashboardConfigItemDTO> res = new ArrayList<>();
        for (DashboardConfig c : paraGuardar) {
            Widget w = c.getWidget();
            res.add(DashboardConfigItemDTO.builder()
                    .widget(w.name())
                    .titulo(w.getTitulo())
                    .descripcion(w.getDescripcion())
                    .tipoVisual(w.getTipoVisual())
                    .orden(c.getOrden())
                    .activo(c.getActivo())
                    .permitido(true)
                    .build());
        }
        return res;
    }

    private ContextoUsuario resolverContextoUsuario() {
        return resolverContextoUsuario(null);
    }

    private ContextoUsuario resolverContextoUsuario(UUID tenantIdOverride) {
        UUID tenantId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        String rol = TenantContext.getUserRole();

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

        boolean esSuperAdmin = "ROLE_SUPER_ADMIN".equalsIgnoreCase(rol);
        if (esSuperAdmin && tenantIdOverride != null) {
            tenantId = tenantIdOverride;
        }

        if (tenantId == null && !esSuperAdmin) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "No se pudo resolver el Tenant ID del usuario en sesión.");
        }
        if (rol == null) {
            rol = "ROLE_ADMIN_EMPRESA";
        }

        boolean esVendedor = "ROLE_VENDEDOR".equalsIgnoreCase(rol);
        return new ContextoUsuario(tenantId, userId, rol, esVendedor);
    }

    private record ContextoUsuario(UUID tenantId, UUID usuarioId, String rol, boolean esVendedor) {}
}

