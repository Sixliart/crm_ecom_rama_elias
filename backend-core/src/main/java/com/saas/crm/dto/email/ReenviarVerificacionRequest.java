package com.saas.crm.dto.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ReenviarVerificacionRequest(
        @NotBlank(message = "El correo electrónico es requerido")
        @Email(message = "Formato de correo electrónico inválido")
        String email
) {}

