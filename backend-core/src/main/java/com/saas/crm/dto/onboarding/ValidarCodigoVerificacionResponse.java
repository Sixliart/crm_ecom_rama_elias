package com.saas.crm.dto.onboarding;

public record ValidarCodigoVerificacionResponse(
        boolean valido,
        String mensaje,
        String email,
        String verificationToken
) {}
