package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.reporte.*;
import com.saas.crm.service.FastApiClientService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Controlador Proxy para el Módulo de Reportes y Analítica Comercial Multi-Tenant.
 *
 * <p>Base URL: {@code /api/v1/admin/reportes}</p>
 * <p>Acceso restringido a {@code ROLE_ADMIN_EMPRESA} y {@code ROLE_SUPER_ADMIN}.</p>
 *
 * <p>Resuelve el {@code tenantId} de forma segura desde el {@link Usuario} en sesión
 * autenticado y delega las operaciones analíticas al microservicio FastAPI.</p>
 */
@RestController
@RequestMapping("/api/v1/admin/reportes")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
public class ReporteController {

    private final FastApiClientService fastApiClientService;

    /**
     * Retorna los KPIs ejecutivos resumidos del mes en curso para el tenant autenticado.
     *
     * <p>GET {@code /api/v1/admin/reportes/kpis-resumen}</p>
     */
    @GetMapping("/kpis-resumen")
    public ResponseEntity<KpiResumenDTO> getKpisResumen(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(fastApiClientService.obtenerKpisResumen(resolvedTenantId));
    }

    /**
     * Retorna el análisis de ventas cronológico, ventas por sucursal y top productos.
     *
     * <p>GET {@code /api/v1/admin/reportes/ventas-rendimiento?fechaInicio=...&fechaFin=...}</p>
     */
    @GetMapping("/ventas-rendimiento")
    public ResponseEntity<VentasRendimientoDTO> getVentasRendimiento(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(fastApiClientService.obtenerVentasRendimiento(resolvedTenantId, fechaInicio, fechaFin));
    }

    /**
     * Retorna el embudo de conversión de prospectos CRM (Pipeline Funnel).
     *
     * <p>GET {@code /api/v1/admin/reportes/crm-funnel}</p>
     */
    @GetMapping("/crm-funnel")
    public ResponseEntity<CrmFunnelDTO> getCrmFunnel(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(fastApiClientService.obtenerCrmFunnel(resolvedTenantId));
    }

    /**
     * Retorna el ranking de clientes por Customer Lifetime Value (CLV).
     *
     * <p>GET {@code /api/v1/admin/reportes/clv?limit=10}</p>
     */
    @GetMapping("/clv")
    public ResponseEntity<ClvRankingDTO> getClv(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(defaultValue = "10") Integer limit,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = fastApiClientService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(fastApiClientService.obtenerClv(resolvedTenantId, limit));
    }
}
