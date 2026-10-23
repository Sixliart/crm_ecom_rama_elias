package com.saas.crm.service;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.reporte.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Servicio cliente para consumir los endpoints analíticos de FastAPI (puerto 8000).
 *
 * <p>Inyecta obligatoriamente el header {@code X-Tenant-ID} resuelto a partir del
 * {@link Usuario} en sesión para mantener el aislamiento lógico multi-tenant.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FastApiClientService {

    private final RestClient fastApiRestClient;

    /**
     * Resuelve el tenantId a partir del usuario en sesión o del parámetro opcional (para SuperAdmin).
     *
     * @param usuarioAuth      usuario autenticado vía Spring Security
     * @param tenantIdOverride tenantId opcional si el usuario es SUPER_ADMIN
     * @return UUID del tenant validado
     */
    public UUID resolverTenantId(Usuario usuarioAuth, UUID tenantIdOverride) {
        if (tenantIdOverride != null) {
            return tenantIdOverride;
        }
        if (usuarioAuth != null && usuarioAuth.getTenant() != null) {
            return usuarioAuth.getTenant().getId();
        }
        throw new ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "No se pudo resolver el Tenant ID del usuario en sesión ni se especificó un tenantId válido."
        );
    }

    /**
     * GET /api/v1/analytics/kpis-resumen
     */
    public KpiResumenDTO obtenerKpisResumen(UUID tenantId) {
        log.info("Invocando FastAPI /api/v1/analytics/kpis-resumen para tenant: {}", tenantId);
        return fastApiRestClient.get()
                .uri("/api/v1/analytics/kpis-resumen")
                .header("X-Tenant-ID", tenantId.toString())
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    log.error("Error al invocar FastAPI kpis-resumen. Status: {}", resp.getStatusCode());
                    throw new ResponseStatusException(resp.getStatusCode(), "Error en microservicio analítico FastAPI");
                })
                .body(KpiResumenDTO.class);
    }

    /**
     * GET /api/v1/analytics/ventas-rendimiento?fechaInicio=...&fechaFin=...
     */
    public VentasRendimientoDTO obtenerVentasRendimiento(UUID tenantId, LocalDate fechaInicio, LocalDate fechaFin) {
        log.info("Invocando FastAPI /api/v1/analytics/ventas-rendimiento para tenant: {}", tenantId);
        return fastApiRestClient.get()
                .uri(uriBuilder -> {
                    uriBuilder.path("/api/v1/analytics/ventas-rendimiento");
                    if (fechaInicio != null) {
                        uriBuilder.queryParam("fechaInicio", fechaInicio.toString());
                    }
                    if (fechaFin != null) {
                        uriBuilder.queryParam("fechaFin", fechaFin.toString());
                    }
                    return uriBuilder.build();
                })
                .header("X-Tenant-ID", tenantId.toString())
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    log.error("Error al invocar FastAPI ventas-rendimiento. Status: {}", resp.getStatusCode());
                    throw new ResponseStatusException(resp.getStatusCode(), "Error en microservicio analítico FastAPI");
                })
                .body(VentasRendimientoDTO.class);
    }

    /**
     * GET /api/v1/analytics/crm-funnel
     */
    public CrmFunnelDTO obtenerCrmFunnel(UUID tenantId) {
        log.info("Invocando FastAPI /api/v1/analytics/crm-funnel para tenant: {}", tenantId);
        return fastApiRestClient.get()
                .uri("/api/v1/analytics/crm-funnel")
                .header("X-Tenant-ID", tenantId.toString())
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    log.error("Error al invocar FastAPI crm-funnel. Status: {}", resp.getStatusCode());
                    throw new ResponseStatusException(resp.getStatusCode(), "Error en microservicio analítico FastAPI");
                })
                .body(CrmFunnelDTO.class);
    }

    /**
     * GET /api/v1/analytics/clv?limit=...
     */
    public ClvRankingDTO obtenerClv(UUID tenantId, Integer limit) {
        log.info("Invocando FastAPI /api/v1/analytics/clv para tenant: {}", tenantId);
        int lim = (limit != null && limit > 0) ? limit : 10;
        return fastApiRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/v1/analytics/clv")
                        .queryParam("limit", lim)
                        .build())
                .header("X-Tenant-ID", tenantId.toString())
                .retrieve()
                .onStatus(HttpStatusCode::isError, (req, resp) -> {
                    log.error("Error al invocar FastAPI clv. Status: {}", resp.getStatusCode());
                    throw new ResponseStatusException(resp.getStatusCode(), "Error en microservicio analítico FastAPI");
                })
                .body(ClvRankingDTO.class);
    }
}
