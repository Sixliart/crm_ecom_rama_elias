package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CarritoResponse(
        UUID id,
        String sessionToken,
        List<CarritoItemResponse> items,
        BigDecimal subtotal,
        int totalItems
) {}
