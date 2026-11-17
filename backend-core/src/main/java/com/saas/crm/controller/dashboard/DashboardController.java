package com.saas.crm.controller.dashboard;

import com.saas.crm.dto.dashboard.DashboardConfigItemDTO;
import com.saas.crm.dto.dashboard.DashboardWidgetResponseDTO;
import com.saas.crm.service.dashboard.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Controlador REST para el Dashboard Dinámico del panel de administración y vendedores.
 *
 * <p>Provee endpoints para el consumo de métricas en tiempo real por widget,
 * y la persistencia de configuración personalizada (orden y visibilidad) por usuario.</p>
 */
@RestController
@RequestMapping({"/api/dashboard", "/api/v1/dashboard"})
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
public class DashboardController {

    private final DashboardService dashboardService;

    /**
     * Endpoint central para consultar datos de un widget específico con filtros de fechas.
     *
     * @param widget identificador del widget (ej: BALANCE_DEL_MES, VENTAS_HOY_VS_AYER, etc.)
     * @param fechaInicio fecha inicial del rango (opcional, default 1er día del mes)
     * @param fechaFin fecha final del rango (opcional, default hoy)
     * @return DTO con datos calculados, metadata y tipo visual
     */
    @GetMapping("/{widget}")
    public ResponseEntity<DashboardWidgetResponseDTO> obtenerWidget(
            @PathVariable String widget,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) java.util.UUID tenantId) {

        log.debug("GET /api/dashboard/{} - fechas: [{} a {}], tenantId: {}", widget, fechaInicio, fechaFin, tenantId);
        DashboardWidgetResponseDTO dto = (tenantId != null)
                ? dashboardService.obtenerDatosWidget(widget, fechaInicio, fechaFin, tenantId)
                : dashboardService.obtenerDatosWidget(widget, fechaInicio, fechaFin);
        return ResponseEntity.ok(dto);
    }

    /** Sobrecarga para compatibilidad directa de tests y llamadas internas */
    public ResponseEntity<DashboardWidgetResponseDTO> obtenerWidget(
            String widget, LocalDate fechaInicio, LocalDate fechaFin) {
        return obtenerWidget(widget, fechaInicio, fechaFin, null);
    }

    /**
     * Obtiene la configuración ordenada de widgets para el usuario autenticado.
     */
    @GetMapping("/config")
    public ResponseEntity<List<DashboardConfigItemDTO>> obtenerConfiguracion() {
        List<DashboardConfigItemDTO> config = dashboardService.obtenerConfiguracionUsuario();
        return ResponseEntity.ok(config);
    }

    /**
     * Actualiza el orden y visibilidad de los widgets para el usuario autenticado.
     */
    @PutMapping("/config")
    public ResponseEntity<List<DashboardConfigItemDTO>> guardarConfiguracion(
            @RequestBody List<DashboardConfigItemDTO> items) {

        List<DashboardConfigItemDTO> actualizada = dashboardService.guardarConfiguracionUsuario(items);
        return ResponseEntity.ok(actualizada);
    }

    /**
     * Lista todos los widgets soportados por la plataforma junto con sus permisos para el rol actual.
     */
    @GetMapping("/widgets")
    public ResponseEntity<List<DashboardConfigItemDTO>> listarWidgets() {
        return ResponseEntity.ok(dashboardService.listarCatalogoWidgets());
    }
}

