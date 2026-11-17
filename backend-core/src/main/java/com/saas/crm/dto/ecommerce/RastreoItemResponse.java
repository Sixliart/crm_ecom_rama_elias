package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;

public record RastreoItemResponse(
        String productoNombre,
        String varianteNombre,
        Integer cantidad,
        BigDecimal subtotal
) {}

