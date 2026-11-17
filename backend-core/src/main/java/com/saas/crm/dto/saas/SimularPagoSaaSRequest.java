package com.saas.crm.dto.saas;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record SimularPagoSaaSRequest(
        @NotNull(message = "El tenantId es obligatorio")
        UUID tenantId,

        Integer planId,

        @NotNull(message = "El monto es obligatorio")
        BigDecimal monto,

        String metodoPago,

        String estado,

        Integer mesesExtender
) {}

