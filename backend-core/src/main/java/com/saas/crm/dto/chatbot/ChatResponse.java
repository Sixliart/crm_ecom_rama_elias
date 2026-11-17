package com.saas.crm.dto.chatbot;

import java.util.UUID;

/**
 * DTO para enviar la respuesta del chatbot al cliente.
 */
public record ChatResponse(
        String response,
        UUID conversationId
) {
}
