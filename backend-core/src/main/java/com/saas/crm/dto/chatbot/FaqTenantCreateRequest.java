package com.saas.crm.dto.chatbot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * DTO para crear/actualizar una FAQ.
 */
public record FaqTenantCreateRequest(
        @NotBlank(message = "La pregunta es obligatoria")
        String pregunta,
        @NotBlank(message = "La respuesta es obligatoria")
        String respuesta,
        @NotNull(message = "El orden es obligatorio")
        Integer orden,
        Boolean activo
) {
}
