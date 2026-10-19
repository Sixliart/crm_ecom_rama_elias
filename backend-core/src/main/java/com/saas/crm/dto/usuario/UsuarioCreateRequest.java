package com.saas.crm.dto.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada para aprovisionar un nuevo usuario operacional en un Tenant.
 *
 * @param nombreCompleto nombre completo del usuario
 * @param email          dirección de correo electrónico (debe ser única globalmente)
 * @param password       contraseña en texto plano (mínimo 6 caracteres); se almacenará hasheada con BCrypt
 * @param rolId          ID del rol a asignar (puede ser rol global o dinámico del tenant)
 * @param sucursalId     ID de la sucursal asignada (opcional, para aislamiento por sucursal)
 */
public record UsuarioCreateRequest(

        @NotBlank(message = "El nombre completo es obligatorio")
        String nombreCompleto,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email debe tener un formato válido")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
        String password,

        @NotNull(message = "El rol es obligatorio")
        Integer rolId,

        Integer sucursalId // Opcional: null si el usuario tiene acceso a todas las sucursales
) {}
