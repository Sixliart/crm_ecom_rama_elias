package com.saas.crm.dto.inventario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Payload para solicitar un traspaso atómico de uno o varios productos entre dos sucursales del mismo tenant.
 */
public record TransferenciaLoteRequest(
        @NotNull(message = "La sucursal de origen es obligatoria")
        Integer sucursalOrigenId,

        @NotNull(message = "La sucursal de destino es obligatoria")
        Integer sucursalDestinoId,

        @Size(max = 255, message = "El motivo no puede exceder 255 caracteres")
        String motivo,

        @NotEmpty(message = "La lista de ítems a transferir no puede estar vacía")
        @Valid
        List<TransferenciaItemRequest> items
) {}

