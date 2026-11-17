package com.saas.crm.dto.onboarding;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO inmutable de respuesta al iniciar una sesión de pago asíncrono con código QR.
 */
public record IniciarPagoQRResponse(
        UUID transaccionId,
        BigDecimal monto,
        String planNombre,
        LocalDateTime fechaExpiracion,
        String qrPayload
) {}
