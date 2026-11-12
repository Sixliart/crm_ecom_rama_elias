package com.saas.crm.dto.inventario;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO inmutable (Java 21 record) que representa una entrada en el Kardex de inventario.
 */
public record MovimientoInventarioResponse(
        UUID id,
        Integer sucursalId,
        String sucursalNombre,
        String productoNombre,
        String varianteNombre,
        String sku,
        String tipoMovimiento,
        Integer cantidad,
        Integer stockAnterior,
        Integer stockNuevo,
        String referenciaDocumento,
        String motivo,
        String usuarioNombre,
        LocalDateTime fechaHora
) {}

