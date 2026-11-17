package com.saas.crm.dto.inventario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Payload para solicitar un traspaso atómico de inventario entre dos sucursales del mismo tenant.
 * Soporta tanto el traspaso de un solo ítem como de múltiples ítems en lote.
 */
public record TransferenciaStockRequest(
        @NotNull(message = "La sucursal de origen es obligatoria")
        Integer sucursalOrigenId,

        @NotNull(message = "La sucursal de destino es obligatoria")
        Integer sucursalDestinoId,

        UUID varianteProductoId,

        @Min(value = 1, message = "La cantidad a transferir debe ser al menos 1")
        Integer cantidad,

        @Size(max = 255, message = "El motivo no puede exceder 255 caracteres")
        String motivo,

        @Valid
        List<TransferenciaItemRequest> items
) {
    public TransferenciaStockRequest(
            Integer sucursalOrigenId,
            Integer sucursalDestinoId,
            UUID varianteProductoId,
            Integer cantidad,
            String motivo
    ) {
        this(sucursalOrigenId, sucursalDestinoId, varianteProductoId, cantidad, motivo, null);
    }

    /**
     * Devuelve la lista unificada de ítems a transferir a partir de {@code items} o de los campos planos.
     */
    public List<TransferenciaItemRequest> obtenerItemsNormalizados() {
        if (items != null && !items.isEmpty()) {
            return items;
        }
        if (varianteProductoId != null && cantidad != null) {
            return List.of(new TransferenciaItemRequest(varianteProductoId, cantidad));
        }
        return List.of();
    }
}
