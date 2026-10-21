package com.saas.crm.dto.usuario;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Respuesta inmutable con los datos públicos de un usuario operacional.
 *
 * @param id             identificador único del usuario
 * @param tenantId       UUID del tenant al que pertenece
 * @param nombreCompleto nombre y apellidos del usuario
 * @param email          dirección de correo electrónico
 * @param rolNombre      nombre del rol asignado
 * @param rolId          ID del rol asignado
 * @param avatarUrl      URL de foto de perfil
 * @param activo         indica si la cuenta está habilitada
 * @param createdAt      fecha y hora de creación del registro
 * @param sucursalNombre nombre de la sucursal asignada (opcional)
 * @param sucursalId     ID de la sucursal asignada (opcional)
 */
public record UsuarioResponse(
        UUID id,
        UUID tenantId,
        String nombreCompleto,
        String email,
        String rolNombre,
        Integer rolId,
        String avatarUrl,
        Boolean activo,
        LocalDateTime createdAt,
        String sucursalNombre,
        Integer sucursalId
) {
    public UsuarioResponse(
            UUID id,
            UUID tenantId,
            String nombreCompleto,
            String email,
            String rolNombre,
            Integer rolId,
            Boolean activo,
            LocalDateTime createdAt
    ) {
        this(id, tenantId, nombreCompleto, email, rolNombre, rolId, null, activo, createdAt, null, null);
    }
}
