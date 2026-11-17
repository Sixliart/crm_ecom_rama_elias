package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;
import java.util.UUID;

public record CatalogoVarianteResponse(
        UUID id,
        String sku,
        String nombreVariante,
        BigDecimal precio,
        int stockDisponible,
        boolean disponible
) {}
