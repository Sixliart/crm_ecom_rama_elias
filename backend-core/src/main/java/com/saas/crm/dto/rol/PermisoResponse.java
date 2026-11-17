package com.saas.crm.dto.rol;

/**
 * DTO de respuesta para permisos.
 */
public record PermisoResponse(
                Integer id,
                String codigo,
                String nombre,
                String descripcion,
                String modulo, // Campo derivado para agrupación en frontend
                String accion // Campo derivado para acciones (view, create, edit, delete, etc.)
) {
}
