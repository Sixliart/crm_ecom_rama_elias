package com.saas.crm.dto.pedido;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Línea de detalle para la creación de un nuevo pedido.
 */
public record PedidoItemRequest(
        @NotNull(message = "La variante del producto es obligatoria.")
        UUID varianteId,

        @NotNull(message = "La cantidad es obligatoria.")
        @Min(value = 1, message = "La cantidad debe ser mayor o igual a 1.")
        Integer cantidad,

        BigDecimal precioUnitario
) {}
