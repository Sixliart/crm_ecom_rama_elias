package com.saas.crm.dto.usuario;

import com.saas.crm.domain.entity.Usuario;

import java.util.UUID;

/**
 * DTO de respuesta para el perfil de usuario.
 */
public record UsuarioPerfilResponse(
        UUID id,
        String nombreCompleto,
        String email,
        String cargo,
        String telefono,
        String avatarUrl,
        String rol,
        UUID tenantId,
        String tenantNombre
) {
    public static UsuarioPerfilResponse fromEntity(Usuario usuario) {
        UUID tenantId = usuario.getTenant() != null ? usuario.getTenant().getId() : null;
        String tenantNombre = usuario.getTenant() != null ? usuario.getTenant().getNombreComercial() : null;
        String rolNombre = usuario.getRol() != null ? usuario.getRol().getNombre() : null;

        return new UsuarioPerfilResponse(
                usuario.getId(),
                usuario.getNombreCompleto(),
                usuario.getEmail(),
                usuario.getCargo(),
                usuario.getTelefono(),
                usuario.getAvatarUrl(),
                rolNombre,
                tenantId,
                tenantNombre
        );
    }
}
