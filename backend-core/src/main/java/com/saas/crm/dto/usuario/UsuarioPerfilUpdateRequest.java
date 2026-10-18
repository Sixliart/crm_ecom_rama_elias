package com.saas.crm.dto.usuario;

import jakarta.validation.constraints.NotBlank;

/**
 * DTO para la actualización de datos del perfil de usuario.
 */
public record UsuarioPerfilUpdateRequest(
        @NotBlank(message = "El nombre completo es obligatorio")
        String nombreCompleto,

        String cargo,

        String telefono,

        String avatarUrl
) {}
