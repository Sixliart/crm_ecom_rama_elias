package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;
import java.util.UUID;

public record CarritoItemResponse(
        Long id,
        UUID varianteId,
        String productoNombre,
        String varianteNombre,
        String sku,
        BigDecimal precioUnitario,
        int cantidad,
        BigDecimal subtotal,
        int stockDisponible
) {}
