package com.saas.crm.dto.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * DTO para la actualización de la configuración corporativa del Tenant.
 */
public record TenantConfigUpdateRequest(
        @NotBlank(message = "El nombre comercial es obligatorio")
        String nombreComercial,

        String logoUrl,

        @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "El color primario debe tener un formato hexadecimal válido (ej. #2563EB)")
        String colorPrimario,

        @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "El color secundario debe tener un formato hexadecimal válido (ej. #0F172A)")
        String colorSecundario,

        @NotBlank(message = "La moneda es obligatoria")
        String moneda,

        @NotBlank(message = "La zona horaria es obligatoria")
        String zonaHoraria,

        @NotBlank(message = "El idioma es obligatorio")
        String idioma
) {}
