package com.saas.crm.dto.onboarding;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record EnviarCodigoVerificacionRequest(
        @NotBlank(message = "El correo electrónico es obligatorio")
        @Email(message = "Formato de correo electrónico inválido")
        String email,

        @NotBlank(message = "El nombre del administrador es obligatorio")
        String nombreCompleto,

        @NotBlank(message = "El subdominio es obligatorio")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "El subdominio solo puede contener letras minúsculas, números y guiones")
        String subdominio
) {}
