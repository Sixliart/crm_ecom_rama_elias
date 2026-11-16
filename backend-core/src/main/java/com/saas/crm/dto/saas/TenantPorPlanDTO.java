package com.saas.crm.dto.saas;

import java.math.BigDecimal;

public record TenantPorPlanDTO(
        Integer planId,
        String planNombre,
        long cantidadTenants,
        double porcentaje,
        BigDecimal mrrAportado
) {}

