package com.saas.crm.dto.soporte;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Representación inmutable de respuesta para un ticket de soporte.
 */
public record TicketSoporteResponse(
        UUID id,
        String numeroTicket,
        UUID pedidoId,
        String numeroPedido,
        UUID clienteId,
        String clienteNombre,
        String nombreContacto,
        String emailContacto,
        String telefonoContacto,
        String asunto,
        String descripcion,
        String respuestaResolucion,
        String prioridad,
        String estado,
        String canalOrigen,
        UUID usuarioAsignadoId,
        String usuarioAsignadoNombre,
        LocalDateTime createdAt,
        LocalDateTime fechaCierre
) {}

