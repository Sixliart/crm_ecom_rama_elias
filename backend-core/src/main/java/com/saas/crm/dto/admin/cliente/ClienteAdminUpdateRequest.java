package com.saas.crm.dto.admin.cliente;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClienteAdminUpdateRequest(
        @NotBlank(message = "El nombre o razón social es obligatorio.")
        @Size(max = 200, message = "El nombre no puede exceder 200 caracteres.")
        String razonSocialONombre,

        @Size(max = 50, message = "El CI/NIT no puede exceder 50 caracteres.")
        String ciNit,

        @Email(message = "El formato de correo electrónico no es válido.")
        @Size(max = 150, message = "El correo no puede exceder 150 caracteres.")
        String email,

        @Size(max = 50, message = "El teléfono no puede exceder 50 caracteres.")
        String telefono,

        String direccion,

        Boolean activo
) {}
