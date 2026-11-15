package com.saas.crm.dto.chatbot;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

/**
 * DTO para recibir una solicitud de chat del cliente.
 */
public record ChatRequest(
        @NotBlank(message = "El mensaje es obligatorio")
        String message,
        UUID conversationId
) {
}
