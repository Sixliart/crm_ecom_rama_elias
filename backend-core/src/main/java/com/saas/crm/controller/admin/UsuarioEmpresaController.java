package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.UsuarioCreateRequest;
import com.saas.crm.dto.usuario.UsuarioResponse;
import com.saas.crm.service.UsuarioEmpresaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/usuarios")
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class UsuarioEmpresaController {

    private final UsuarioEmpresaService usuarioEmpresaService;

    @GetMapping
    public List<UsuarioResponse> listarUsuarios(
            @AuthenticationPrincipal Usuario usuarioAuth) {
        UUID tenantId = usuarioAuth.getTenant() != null ? usuarioAuth.getTenant().getId() : null;
        return usuarioEmpresaService.listarUsuariosPorTenant(tenantId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crearVendedor(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @Valid @RequestBody UsuarioCreateRequest request) {
        UUID tenantId = usuarioAuth.getTenant() != null ? usuarioAuth.getTenant().getId() : null;
        return usuarioEmpresaService.crearVendedor(tenantId, request);
    }

    @PatchMapping("/{id}/toggle-activo")
    public UsuarioResponse toggleActivo(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id) {
        UUID tenantId = usuarioAuth.getTenant() != null ? usuarioAuth.getTenant().getId() : null;
        return usuarioEmpresaService.cambiarEstadoActivo(tenantId, id, usuarioAuth);
    }

    @PutMapping("/{id}")
    public UsuarioResponse actualizarUsuario(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @Valid @RequestBody UsuarioCreateRequest request) {
        UUID tenantId = usuarioAuth.getTenant() != null ? usuarioAuth.getTenant().getId() : null;
        return usuarioEmpresaService.actualizarUsuario(tenantId, id, request, usuarioAuth);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarUsuario(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id) {
        UUID tenantId = usuarioAuth.getTenant() != null ? usuarioAuth.getTenant().getId() : null;
        usuarioEmpresaService.eliminarUsuario(tenantId, id, usuarioAuth);
    }
}
