package com.saas.crm.dto.saas;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * DTO para la creación o actualización de un plan comercial SaaS.
 */
public record PlanSaaSSaveRequest(
        @NotBlank(message = "El nombre del plan es obligatorio")
        String nombre,

        @NotNull(message = "El precio mensual es obligatorio")
        @DecimalMin(value = "0.0", inclusive = true, message = "El precio no puede ser negativo")
        BigDecimal precioMensual,

        @NotNull(message = "El límite de usuarios es obligatorio")
        Integer limiteUsuarios,

        @NotNull(message = "El límite de productos es obligatorio")
        Integer limiteProductos,

        Integer limiteSucursales,

        Integer limiteConsultasIa,

        Boolean activo
) {}

