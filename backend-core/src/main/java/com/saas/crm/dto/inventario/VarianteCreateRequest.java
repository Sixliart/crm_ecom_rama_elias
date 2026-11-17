package com.saas.crm.dto.inventario;

import com.saas.crm.security.campo.CampoProtegido;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Payload para crear una variante de producto dentro de un {@link ProductoCreateRequest}.
 *
 * @param sku                 Código de referencia único dentro del tenant (requerido, máx. 60 caracteres).
 * @param nombreVariante      Nombre descriptivo de la variante (requerido, máx. 100 caracteres).
 * @param precio              Precio de venta; debe ser &ge; 0 (requerido).
 * @param costo               Costo de adquisición de la variante; debe ser &ge; 0 (opcional, default 0.00).
 * @param proveedorReferencia Código o referencia del proveedor (opcional, máx. 120 caracteres).
 * @param stockInicial        Unidades físicas iniciales de stock (opcional; si se provee, se crea el registro de stock).
 * @param sucursalIdInicial   ID de la sucursal donde inicializar el stock (requerido si {@code stockInicial} &gt; 0).
 */
public record VarianteCreateRequest(

        @NotBlank(message = "El SKU es obligatorio.")
        @Size(max = 60, message = "El SKU no puede superar los 60 caracteres.")
        String sku,

        @NotBlank(message = "El nombre de la variante es obligatorio.")
        @Size(max = 100, message = "El nombre de la variante no puede superar los 100 caracteres.")
        String nombreVariante,

        @NotNull(message = "El precio es obligatorio.")
        @DecimalMin(value = "0.00", message = "El precio debe ser mayor o igual a 0.")
        BigDecimal precio,

        @CampoProtegido("producto.precioCosto")
        @DecimalMin(value = "0.0", message = "El costo debe ser mayor o igual a 0.")
        BigDecimal costo,

        @Size(max = 120, message = "La referencia de proveedor no puede superar los 120 caracteres.")
        String proveedorReferencia,

        Integer stockInicial,

        Integer sucursalIdInicial,

        Integer sucursalId
) {
    public VarianteCreateRequest(
            String sku,
            String nombreVariante,
            BigDecimal precio,
            Integer stockInicial,
            Integer sucursalIdInicial,
            Integer sucursalId
    ) {
        this(sku, nombreVariante, precio, BigDecimal.ZERO, null, stockInicial, sucursalIdInicial, sucursalId);
    }

    public Integer getSucursalEfectiva() {
        return sucursalId != null ? sucursalId : sucursalIdInicial;
    }

    public BigDecimal getCostoEfectivo() {
        return costo != null ? costo : BigDecimal.ZERO;
    }
}
