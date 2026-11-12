package com.saas.crm.dto.inventario;

import java.util.List;

/**
 * Respuesta inmutable tras un traspaso atómico exitoso entre sucursales.
 */
public record TransferenciaStockResponse(
        String referenciaDocumento,
        String mensaje,
        MovimientoInventarioResponse salida,
        MovimientoInventarioResponse entrada,
        List<MovimientoInventarioResponse> movimientos
) {
    public TransferenciaStockResponse(
            String referenciaDocumento,
            String mensaje,
            MovimientoInventarioResponse salida,
            MovimientoInventarioResponse entrada
    ) {
        this(referenciaDocumento, mensaje, salida, entrada,
                salida != null && entrada != null ? List.of(salida, entrada) : List.of());
    }
}
