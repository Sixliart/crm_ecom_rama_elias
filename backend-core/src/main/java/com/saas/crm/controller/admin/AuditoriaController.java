package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.auditoria.BitacoraAuditoriaResponse;
import com.saas.crm.service.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Controlador REST para la consulta de la bitácora de auditoría del sistema.
 * Restringido a administradores de empresa y super administradores con protección Anti-IDOR.
 */
@RestController
@RequestMapping({"/api/v1/admin/auditoria", "/api/v1/admin/bitacora"})
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    /**
     * Endpoint paginado para listar los eventos de bitácora y auditoría.
     * <p>
     * Para roles de empresa (ej. {@code ADMIN_EMPRESA}), el {@code tenantId} se obtiene estrictamente
     * desde el token JWT autenticado ({@link Usuario#getTenant()}), evitando cualquier vulnerabilidad IDOR.
     * Para {@code SUPER_ADMIN}, permite filtrar opcionalmente por un {@code tenantId} específico.
     * </p>
     *
     * @param usuario  usuario autenticado inyectado por Spring Security
     * @param tenantId filtro opcional de tenant únicamente accesible por SUPER_ADMIN
     * @param pageable parámetros de paginación (tamaño, número de página y orden)
     * @return página con los registros de auditoría {@link BitacoraAuditoriaResponse}
     */
    @GetMapping
    public Page<BitacoraAuditoriaResponse> listarAuditoria(
            @AuthenticationPrincipal Usuario usuario,
            @RequestParam(required = false) UUID tenantId,
            @PageableDefault(size = 20, sort = "fechaHora", direction = Sort.Direction.DESC) Pageable pageable) {

        boolean isSuperAdmin = usuario.getRol() != null && "ROLE_SUPER_ADMIN".equals(usuario.getRol().getNombre());

        UUID resolvedTenantId;
        if (isSuperAdmin) {
            resolvedTenantId = (tenantId != null) ? tenantId : (usuario.getTenant() != null ? usuario.getTenant().getId() : null);
        } else {
            // Protección estricta Anti-IDOR para administradores de empresa
            if (usuario.getTenant() == null) {
                throw new AccessDeniedException("Acceso no autorizado: usuario sin empresa asociada.");
            }
            resolvedTenantId = usuario.getTenant().getId();
        }

        return auditoriaService.listarPorTenant(resolvedTenantId, pageable);
    }
}
