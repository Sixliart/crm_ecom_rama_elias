package com.saas.crm.dto.saas;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO de respuesta que representa un Tenant registrado en la plataforma.
 * Incluye datos comerciales, plan, estados y métricas de acceso.
 */
public record TenantResponse(
        UUID id,
        String nombreComercial,
        String subdominio,
        String estadoSuscripcion,
        Integer planSaaSId,
        String planNombre,
        Boolean activo,
        LocalDateTime fechaAlta,
        LocalDateTime ultimoAcceso,
        LocalDateTime fechaVencimientoPlan
) {
    /** Constructor de compatibilidad */
    public TenantResponse(UUID id, String nombreComercial, String subdominio, String estadoSuscripcion, String planNombre, Boolean activo) {
        this(id, nombreComercial, subdominio, estadoSuscripcion, null, planNombre, activo, null, null, null);
    }
}
