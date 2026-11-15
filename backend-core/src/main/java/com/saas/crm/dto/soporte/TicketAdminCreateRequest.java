package com.saas.crm.dto.soporte;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Solicitud interna desde el panel administrativo (detalle de pedido o bandeja directa)
 * para abrir un ticket de soporte.
 */
public record TicketAdminCreateRequest(
        UUID pedidoId,
        UUID clienteId,

        @NotBlank(message = "El nombre de contacto es obligatorio")
        @Size(max = 150, message = "El nombre de contacto no puede exceder 150 caracteres")
        String nombreContacto,

        @Size(max = 150, message = "El correo electrónico no puede exceder 150 caracteres")
        String emailContacto,

        @Size(max = 40, message = "El teléfono no puede exceder 40 caracteres")
        String telefonoContacto,

        @NotBlank(message = "El asunto es obligatorio")
        @Size(max = 200, message = "El asunto no puede exceder 200 caracteres")
        String asunto,

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 2000, message = "La descripción no puede exceder 2000 caracteres")
        String descripcion,

        String prioridad,
        String canalOrigen
) {}

