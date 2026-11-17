package com.saas.crm.controller.campo;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.NivelPermisoCampo;
import com.saas.crm.dto.campo.MatrizPermisosCampoResponse;
import com.saas.crm.dto.campo.PermisoCampoItemDTO;
import com.saas.crm.service.campo.PermisoCampoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controlador REST para permisos a nivel de campo (Field-Level Permissions).
 *
 * <p>Endpoints provistos:
 * <ul>
 *   <li>{@code GET /api/permisos/campos/me} - Permisos efectivos del usuario actual (cualquier autenticado).</li>
 *   <li>{@code GET /api/permisos/campos} - Matriz completa roles × campos (solo admin del tenant).</li>
 *   <li>{@code PUT /api/permisos/campos} - Guardar matriz de permisos (solo admin del tenant).</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping({"/api/permisos/campos", "/api/v1/permisos/campos"})
@RequiredArgsConstructor
@Slf4j
public class PermisoCampoController {

    private final PermisoCampoService permisoCampoService;

    /**
     * Retorna los permisos a nivel de campo efectivos del usuario autenticado.
     *
     * <p>GET {@code /api/permisos/campos/me}</p>
     */
    @GetMapping("/me")
    public ResponseEntity<Map<String, NivelPermisoCampo>> obtenerMisPermisos(
            @AuthenticationPrincipal Usuario usuarioAuth) {
        if (usuarioAuth == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no autenticado");
        }
        Map<String, NivelPermisoCampo> permisos = permisoCampoService.obtenerPermisosUsuario(usuarioAuth);
        return ResponseEntity.ok(permisos);
    }

    /**
     * Retorna la matriz completa de roles y campos para el tenant del administrador.
     *
     * <p>GET {@code /api/permisos/campos}</p>
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
    public ResponseEntity<MatrizPermisosCampoResponse> obtenerMatrizPermisos(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID idTenant = resolverTenantId(usuarioAuth, tenantId);
        MatrizPermisosCampoResponse matriz = permisoCampoService.obtenerMatrizPermisos(idTenant);
        return ResponseEntity.ok(matriz);
    }

    /**
     * Guarda la matriz de permisos de campos para los roles del tenant.
     *
     * <p>PUT {@code /api/permisos/campos}</p>
     */
    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
    public ResponseEntity<MatrizPermisosCampoResponse> actualizarPermisos(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody List<PermisoCampoItemDTO> actualizaciones) {

        UUID idTenant = resolverTenantId(usuarioAuth, tenantId);
        permisoCampoService.actualizarPermisos(idTenant, actualizaciones);
        MatrizPermisosCampoResponse actualizada = permisoCampoService.obtenerMatrizPermisos(idTenant);
        return ResponseEntity.ok(actualizada);
    }

    private UUID resolverTenantId(Usuario usuarioAuth, UUID requestedTenantId) {
        if (usuarioAuth == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no autenticado");
        }
        if (requestedTenantId != null && esSuperAdmin(usuarioAuth)) {
            return requestedTenantId;
        }
        if (usuarioAuth.getTenant() != null && usuarioAuth.getTenant().getId() != null) {
            return usuarioAuth.getTenant().getId();
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo determinar el tenant para la operación");
    }

    private boolean esSuperAdmin(Usuario usuario) {
        if (usuario.getRol() != null && "ROLE_SUPER_ADMIN".equalsIgnoreCase(usuario.getRol().getNombre())) {
            return true;
        }
        return usuario.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority()));
    }
}

