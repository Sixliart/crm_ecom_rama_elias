package com.saas.crm.dto.auditoria;

import com.saas.crm.domain.entity.BitacoraAuditoria;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Record inmutable que representa la vista pública de un evento de auditoría.
 *
 * @param id            identificador único del evento
 * @param tenantId      UUID del tenant involucrado (null para eventos globales de SuperAdmin)
 * @param usuarioId     UUID del usuario que ejecutó la acción
 * @param usuarioEmail  correo electrónico del usuario que ejecutó la acción
 * @param usuarioNombre nombre completo del usuario que ejecutó la acción
 * @param accion        código descriptivo de la acción (ej. "INICIO_SESION", "CREAR_VENTA")
 * @param modulo        módulo del sistema afectado (ej. "AUTH", "CRM", "CATALOGO")
 * @param detalle       detalle descriptivo o payload del evento
 * @param ipOrigen      dirección IP desde donde se ejecutó la acción
 * @param fechaHora     marca temporal del evento
 */
public record BitacoraAuditoriaResponse(
        Long id,
        UUID tenantId,
        String tenantNombre,
        UUID usuarioId,
        String usuarioEmail,
        String usuarioNombre,
        String usuarioAvatarUrl,
        String accion,
        String modulo,
        String detalle,
        String ipOrigen,
        LocalDateTime fechaHora
) {

    /** Sobrecarga para compatibilidad sin tenantNombre y usuarioAvatarUrl */
    public BitacoraAuditoriaResponse(
            Long id,
            UUID tenantId,
            UUID usuarioId,
            String usuarioEmail,
            String usuarioNombre,
            String accion,
            String modulo,
            String detalle,
            String ipOrigen,
            LocalDateTime fechaHora
    ) {
        this(id, tenantId, null, usuarioId, usuarioEmail, usuarioNombre, null, accion, modulo, detalle, ipOrigen, fechaHora);
    }

    /** Sobrecarga para compatibilidad sin tenantNombre pero con usuarioAvatarUrl */
    public BitacoraAuditoriaResponse(
            Long id,
            UUID tenantId,
            UUID usuarioId,
            String usuarioEmail,
            String usuarioNombre,
            String usuarioAvatarUrl,
            String accion,
            String modulo,
            String detalle,
            String ipOrigen,
            LocalDateTime fechaHora
    ) {
        this(id, tenantId, null, usuarioId, usuarioEmail, usuarioNombre, usuarioAvatarUrl, accion, modulo, detalle, ipOrigen, fechaHora);
    }

    /**
     * Mapea una entidad {@link BitacoraAuditoria} a su DTO inmutable de respuesta.
     *
     * @param entity entidad persistida
     * @return DTO {@link BitacoraAuditoriaResponse}
     */
    public static BitacoraAuditoriaResponse fromEntity(BitacoraAuditoria entity) {
        String tenantNombre = entity.getTenant() != null ? entity.getTenant().getNombreComercial() : null;
        String email = entity.getUsuario() != null ? entity.getUsuario().getEmail() : null;
        String nombre = entity.getUsuario() != null ? entity.getUsuario().getNombreCompleto() : null;
        String avatarUrl = entity.getUsuario() != null ? entity.getUsuario().getAvatarUrl() : null;

        return new BitacoraAuditoriaResponse(
                entity.getId(),
                entity.getTenantId(),
                tenantNombre,
                entity.getUsuarioId(),
                email,
                nombre,
                avatarUrl,
                entity.getAccion(),
                entity.getModulo(),
                entity.getDetalle(),
                entity.getIpOrigen(),
                entity.getFechaHora()
        );
    }
}
