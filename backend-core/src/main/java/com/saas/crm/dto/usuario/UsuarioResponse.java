package com.saas.crm.dto.usuario;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Respuesta inmutable con los datos de un usuario operacional.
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
        Integer sucursalId,
        @CampoProtegido("empleado.salario")
        BigDecimal salario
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
        this(id, tenantId, nombreCompleto, email, rolNombre, rolId, null, activo, createdAt, null, null, null);
    }

    public UsuarioResponse(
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
        this(id, tenantId, nombreCompleto, email, rolNombre, rolId, avatarUrl, activo, createdAt, sucursalNombre, sucursalId, null);
    }
}
