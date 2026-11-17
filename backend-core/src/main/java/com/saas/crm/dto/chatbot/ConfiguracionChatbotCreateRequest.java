package com.saas.crm.dto.chatbot;

import jakarta.validation.constraints.NotNull;

/**
 * DTO para crear/actualizar la configuración del chatbot.
 */
public record ConfiguracionChatbotCreateRequest(
        String mensajeBienvenida,
        String politicaEnvios,
        String politicaDevoluciones,
        String politicaPagos,
        String horarioAtencion,
        @NotNull(message = "El estado activo es obligatorio")
        Boolean activo
) {
}
