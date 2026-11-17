package com.saas.crm.dto.chatbot;

import java.util.UUID;

/**
 * DTO para responder la configuración del chatbot.
 */
public record ConfiguracionChatbotResponse(
        UUID id,
        String mensajeBienvenida,
        String politicaEnvios,
        String politicaDevoluciones,
        String politicaPagos,
        String horarioAtencion,
        Boolean activo
) {
}
