package com.saas.crm.dto.rol;

import java.util.UUID;

/**
 * DTO de respuesta para permisos.
 */
public record PermisoResponse(
        Integer id,
        String codigo,
        String nombre,
        String descripcion
) {}
