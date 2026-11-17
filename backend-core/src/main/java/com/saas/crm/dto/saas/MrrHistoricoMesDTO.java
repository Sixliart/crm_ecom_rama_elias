package com.saas.crm.dto.saas;

import java.math.BigDecimal;

public record MrrHistoricoMesDTO(
        String mes,
        BigDecimal montoMrr,
        long cobrosRealizados
) {}

