package com.saas.crm.dto.rol;

import java.util.List;
import java.util.UUID;

/**
 * DTO de respuesta para roles.
 */
public record RolResponse(
        Integer id,
        String nombre,
        UUID tenantId,
        List<PermisoResponse> permisos,
        boolean esGlobal // true si tenantId es null (rol global sugerido)
) {}
