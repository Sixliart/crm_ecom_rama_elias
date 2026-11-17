package com.saas.crm.dto.inventario;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Ítem individual dentro de una solicitud de transferencia por lote entre sucursales.
 */
public record TransferenciaItemRequest(
        @NotNull(message = "La variante de producto es obligatoria")
        UUID varianteProductoId,

        @NotNull(message = "La cantidad a transferir es obligatoria")
        @Min(value = 1, message = "La cantidad a transferir debe ser al menos 1")
        Integer cantidad
) {}

