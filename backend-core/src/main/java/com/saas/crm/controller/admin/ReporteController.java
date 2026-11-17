package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.reporte.*;
import com.saas.crm.service.FastApiClientService;
import com.saas.crm.service.reporte.ReporteAnaliticoNativeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Controlador para el Módulo de Reportes y Analítica Comercial Multi-Tenant.
 *
 * <p>Base URL: {@code /api/v1/admin/reportes}</p>
 * <p>Acceso restringido a {@code ROLE_ADMIN_EMPRESA} y {@code ROLE_SUPER_ADMIN}.</p>
 *
 * <p>Ejecuta el cálculo analítico directamente en PostgreSQL vía {@link ReporteAnaliticoNativeService}
 * de forma 100% autónoma en Spring Boot. Si se activa explícitamente {@code fastapi.client.enabled=true},
 * intentará delegar a FastAPI con recuperación automática transparente si el servicio externo no responde.</p>
 */
@RestController
@RequestMapping("/api/v1/admin/reportes")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
public class ReporteController {

    private final FastApiClientService fastApiClientService;
    private final ReporteAnaliticoNativeService reporteAnaliticoNativeService;

    @Value("${fastapi.client.enabled:false}")
    private boolean fastApiEnabled;

    /**
     * Retorna los KPIs ejecutivos resumidos del mes en curso para el tenant autenticado.
     */
    @GetMapping("/kpis-resumen")
    public ResponseEntity<KpiResumenDTO> getKpisResumen(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);

        if (fastApiEnabled) {
            try {
                return ResponseEntity.ok(fastApiClientService.obtenerKpisResumen(resolvedTenantId));
            } catch (Exception e) {
                log.warn("FastAPI no disponible para kpis-resumen ({}), ejecutando cálculo nativo en Spring Boot", e.getMessage());
            }
        }
        return ResponseEntity.ok(reporteAnaliticoNativeService.obtenerKpisResumen(resolvedTenantId));
    }

    /**
     * Retorna el análisis de ventas cronológico, ventas por sucursal y top productos.
     */
    @GetMapping("/ventas-rendimiento")
    public ResponseEntity<VentasRendimientoDTO> getVentasRendimiento(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);

        if (fastApiEnabled) {
            try {
                return ResponseEntity.ok(fastApiClientService.obtenerVentasRendimiento(resolvedTenantId, fechaInicio, fechaFin));
            } catch (Exception e) {
                log.warn("FastAPI no disponible para ventas-rendimiento ({}), ejecutando cálculo nativo en Spring Boot", e.getMessage());
            }
        }
        return ResponseEntity.ok(reporteAnaliticoNativeService.obtenerVentasRendimiento(resolvedTenantId, fechaInicio, fechaFin));
    }

    /**
     * Retorna el embudo de conversión de prospectos CRM (Pipeline Funnel).
     */
    @GetMapping("/crm-funnel")
    public ResponseEntity<CrmFunnelDTO> getCrmFunnel(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);

        if (fastApiEnabled) {
            try {
                return ResponseEntity.ok(fastApiClientService.obtenerCrmFunnel(resolvedTenantId));
            } catch (Exception e) {
                log.warn("FastAPI no disponible para crm-funnel ({}), ejecutando cálculo nativo en Spring Boot", e.getMessage());
            }
        }
        return ResponseEntity.ok(reporteAnaliticoNativeService.obtenerCrmFunnel(resolvedTenantId));
    }

    /**
     * Retorna el ranking de clientes por Customer Lifetime Value (CLV).
     */
    @GetMapping("/clv")
    public ResponseEntity<ClvRankingDTO> getClv(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(defaultValue = "10") Integer limit,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);

        if (fastApiEnabled) {
            try {
                return ResponseEntity.ok(fastApiClientService.obtenerClv(resolvedTenantId, limit));
            } catch (Exception e) {
                log.warn("FastAPI no disponible para clv ({}), ejecutando cálculo nativo en Spring Boot", e.getMessage());
            }
        }
        return ResponseEntity.ok(reporteAnaliticoNativeService.obtenerClv(resolvedTenantId, limit));
    }
}
