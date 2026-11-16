package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.tenant.TenantConfigResponse;
import com.saas.crm.dto.tenant.TenantConfigUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.service.TenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controlador REST para la gestión y personalización de la configuración corporativa del Tenant.
 * <p>
 * Restringido a los roles {@code ADMIN_EMPRESA} y {@code SUPER_ADMIN}. El {@code tenantId} se extrae
 * estrictamente desde {@code @AuthenticationPrincipal}, garantizando el aislamiento Anti-IDOR.
 * </p>
 */
@RestController
@RequestMapping("/api/v1/admin/tenant/configuracion")
@RequiredArgsConstructor
public class TenantConfigController {

    private final TenantService tenantService;

    /**
     * Obtiene la configuración corporativa y visual del tenant correspondiente al usuario autenticado.
     *
     * @param usuario  usuario autenticado con rol ADMIN_EMPRESA, SUPER_ADMIN o VENDEDOR
     * @param tenantId filtro opcional si el usuario es SUPER_ADMIN
     * @return configuración del tenant actual
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
    public ResponseEntity<TenantConfigResponse> obtenerConfiguracion(
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) UUID tenantId) {
        UUID resolvedTenantId = resolverTenantId(usuario, tenantId);
        return ResponseEntity.ok(tenantService.obtenerConfiguracion(resolvedTenantId));
    }

    /** Sobrecarga para compatibilidad directa de pruebas y llamadas internas */
    public ResponseEntity<TenantConfigResponse> obtenerConfiguracion(Usuario usuario) {
        return obtenerConfiguracion(usuario, null);
    }

    /**
     * Actualiza los parámetros corporativos y de diseño (logo, colores, moneda, etc.) del tenant.
     *
     * @param usuario  usuario autenticado con rol ADMIN_EMPRESA o SUPER_ADMIN
     * @param tenantId filtro opcional si el usuario es SUPER_ADMIN
     * @param request  datos actualizados de configuración corporativa
     * @param httpRequest petición HTTP para extracción de IP de auditoría
     * @return configuración actualizada del tenant
     */
    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
    public ResponseEntity<TenantConfigResponse> actualizarConfiguracion(
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody TenantConfigUpdateRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        UUID resolvedTenantId = resolverTenantId(usuario, tenantId);
        String ip = com.saas.crm.service.AuditoriaService.extraerIpCliente(httpRequest);
        return ResponseEntity.ok(tenantService.actualizarConfiguracion(resolvedTenantId, request, usuario.getId(), ip));
    }

    /** Sobrecarga para compatibilidad directa de pruebas y llamadas internas */
    public ResponseEntity<TenantConfigResponse> actualizarConfiguracion(
            Usuario usuario,
            TenantConfigUpdateRequest request) {
        return ResponseEntity.ok(tenantService.actualizarConfiguracion(resolverTenantId(usuario, null), request, usuario.getId()));
    }

    /**
     * Extrae de forma segura el identificador del tenant para evitar vulnerabilidades IDOR.
     */
    private UUID resolverTenantId(Usuario usuario, UUID queryTenantId) {
        if (usuario == null) {
            throw new BadRequestException("No se encontró una sesión de usuario autenticada.");
        }

        boolean isSuperAdmin = usuario.getRol() != null && "ROLE_SUPER_ADMIN".equals(usuario.getRol().getNombre());
        if (isSuperAdmin) {
            if (queryTenantId != null) {
                return queryTenantId;
            }
            if (usuario.getTenant() != null && usuario.getTenant().getId() != null) {
                return usuario.getTenant().getId();
            }
            return tenantService.listarTodos().stream()
                    .map(com.saas.crm.dto.saas.TenantResponse::id)
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("No existen empresas registradas en la plataforma."));
        }

        if (usuario.getTenant() == null || usuario.getTenant().getId() == null) {
            throw new BadRequestException("El usuario autenticado no está vinculado a ninguna empresa.");
        }
        return usuario.getTenant().getId();
    }
}
