package com.saas.crm.dto.soporte;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

/**
 * Solicitud de actualización del estado, prioridad, agente asignado o resolución del ticket.
 */
public record TicketUpdateRequest(
        @NotBlank(message = "El estado del ticket es obligatorio")
        String estado,

        @NotBlank(message = "La prioridad del ticket es obligatoria")
        String prioridad,

        UUID usuarioAsignadoId,

        String respuestaResolucion
) {}

