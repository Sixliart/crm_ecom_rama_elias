package com.saas.crm.dto.cliente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Solicitud de creación de ticket de soporte levantado por un cliente autenticado en la tienda.
 */
public record TicketClienteCreateRequest(
        String numeroPedido,

        @NotBlank(message = "El asunto o motivo del reclamo es obligatorio")
        @Size(max = 200, message = "El asunto no puede exceder 200 caracteres")
        String asunto,

        @NotBlank(message = "La descripción del problema es obligatoria")
        @Size(max = 2000, message = "La descripción no puede exceder 2000 caracteres")
        String descripcion,

        String nombreContacto,
        String emailContacto,
        String telefonoContacto
) {}

