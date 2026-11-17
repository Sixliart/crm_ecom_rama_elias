package com.saas.crm.dto.saas;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PagoSaaSResponse(
        UUID id,
        UUID tenantId,
        String tenantNombre,
        String tenantSubdominio,
        String planNombre,
        BigDecimal monto,
        String metodoPago,
        String transaccionId,
        String estado,
        LocalDateTime createdAt
) {}

