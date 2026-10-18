package com.saas.crm.dto.onboarding;

import java.util.UUID;

/**
 * DTO inmutable de respuesta para el polling de estado de una sesión de pago QR.
 */
public record EstadoPagoQRResponse(
        UUID transaccionId,
        String estado,
        boolean aprobado,
        boolean expirado,
        String mensaje,
        OnboardingResponse onboardingResponse
) {}
