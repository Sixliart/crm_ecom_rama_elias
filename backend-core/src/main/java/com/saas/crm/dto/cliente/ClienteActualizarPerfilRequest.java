package com.saas.crm.dto.cliente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClienteActualizarPerfilRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 200, message = "El nombre no puede exceder 200 caracteres")
        String nombre,

        @Size(max = 50, message = "El teléfono no puede exceder 50 caracteres")
        String telefono,

        String direccion,

        @Size(max = 50, message = "El CI/NIT no puede exceder 50 caracteres")
        String ciNit
) {}

