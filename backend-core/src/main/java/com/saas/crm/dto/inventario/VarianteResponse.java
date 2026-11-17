package com.saas.crm.dto.inventario;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Respuesta de la API con los datos de una variante de producto.
 *
 * @param id                  UUID de la variante.
 * @param productoId          UUID del producto padre.
 * @param sku                 Código de referencia.
 * @param nombreVariante      Nombre descriptivo de la variante.
 * @param precio              Precio de venta.
 * @param costo               Costo de adquisición.
 * @param proveedorReferencia Referencia o código del proveedor.
 * @param activo              Estado de activación.
 * @param stocks              Existencias por sucursal.
 * @param createdAt           Fecha de creación.
 * @param updatedAt           Fecha de última actualización.
 */
public record VarianteResponse(
        UUID id,
        UUID productoId,
        @CampoProtegido("producto.sku")
        String sku,
        String nombreVariante,
        @CampoProtegido("producto.precio")
        BigDecimal precio,
        @CampoProtegido("producto.precioCosto")
        BigDecimal costo,
        String proveedorReferencia,
        Boolean activo,
        java.util.List<StockResponse> stocks,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public VarianteResponse(
            UUID id,
            UUID productoId,
            String sku,
            String nombreVariante,
            BigDecimal precio,
            Boolean activo,
            java.util.List<StockResponse> stocks,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this(id, productoId, sku, nombreVariante, precio, BigDecimal.ZERO, null, activo, stocks, createdAt, updatedAt);
    }
}
