package com.saas.crm.dto.pedido;

import java.math.BigDecimal;
import java.util.UUID;

public record PedidoDetalleItemResponse(
        Long id,
        UUID productoId,
        String productoNombre,
        UUID varianteId,
        String varianteNombre,
        String sku,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {}
