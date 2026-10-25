package com.saas.crm.dto.pedido;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Payload para POST /api/v1/admin/pedidos.
 * Emisión de orden / venta de mostrador en punto de venta.
 */
public record PedidoCreateRequest(
        @NotNull(message = "La sucursal emisora es obligatoria.")
        Integer sucursalId,

        UUID clienteId,

        String metodoPago,

        @NotEmpty(message = "El pedido debe contener al menos un producto.")
        List<@Valid PedidoItemRequest> items
) {}
