package com.saas.crm.dto.saas;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record SuscripcionPorVencerDTO(
        UUID tenantId,
        String tenantNombre,
        String subdominio,
        String planNombre,
        LocalDateTime fechaVencimiento,
        long diasRestantes,
        BigDecimal precioPlan
) {}

