package com.saas.crm.dto.soporte;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Solicitud pública desde la tienda o portal de rastreo para registrar una incidencia postventa.
 */
public record TicketPublicoCreateRequest(
        @NotBlank(message = "El número de pedido es obligatorio")
        String numeroPedido,

        @NotBlank(message = "El nombre de contacto es obligatorio")
        @Size(max = 150, message = "El nombre de contacto no puede exceder 150 caracteres")
        String nombreContacto,

        @Email(message = "El correo electrónico no tiene un formato válido")
        @Size(max = 150, message = "El correo electrónico no puede exceder 150 caracteres")
        String emailContacto,

        @Size(max = 40, message = "El teléfono no puede exceder 40 caracteres")
        String telefonoContacto,

        @NotBlank(message = "El asunto o motivo del reclamo es obligatorio")
        @Size(max = 200, message = "El asunto no puede exceder 200 caracteres")
        String asunto,

        @NotBlank(message = "La descripción del problema es obligatoria")
        @Size(max = 2000, message = "La descripción no puede exceder 2000 caracteres")
        String descripcion
) {}

