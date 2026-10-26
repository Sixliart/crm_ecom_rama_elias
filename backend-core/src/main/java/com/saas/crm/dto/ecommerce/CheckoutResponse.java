package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record CheckoutResponse(
        UUID pedidoId,
        String numeroPedido,
        BigDecimal total,
        LocalDateTime fechaExpiracionReserva,
        String qrPayload,
        String estado,
        String guiaTracking,
        String metodoPago
) {}
