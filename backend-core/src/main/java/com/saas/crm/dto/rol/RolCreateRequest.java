package com.saas.crm.dto.rol;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * DTO de solicitud para crear un rol.
 */
public record RolCreateRequest(
        @NotBlank(message = "El nombre del rol es requerido")
        @Size(max = 50, message = "El nombre del rol no puede exceder 50 caracteres")
        String nombre,

        List<String> permisos, // Lista de códigos de permisos, ej: ["view_dashboard", "view_caja"]

        List<Integer> permisoIds // Lista opcional de IDs de permisos
) {
    public RolCreateRequest(String nombre, List<String> permisos) {
        this(nombre, permisos, null);
    }
}
