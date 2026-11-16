package com.saas.crm.dto.cliente;

import java.math.BigDecimal;
import java.util.UUID;

public record ClientePedidoItemResponse(
        UUID productoId,
        String productoNombre,
        UUID varianteId,
        String varianteNombre,
        String sku,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {}

