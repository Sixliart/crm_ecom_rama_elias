package com.saas.crm.dto.chatbot;

import java.util.UUID;

/**
 * DTO para responder una FAQ.
 */
public record FaqTenantResponse(
        UUID id,
        String pregunta,
        String respuesta,
        Integer orden,
        Boolean activo
) {
}
