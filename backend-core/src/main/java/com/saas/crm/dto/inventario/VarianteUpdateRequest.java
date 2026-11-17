package com.saas.crm.dto.inventario;

import com.saas.crm.security.campo.CampoProtegido;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Payload para actualizar los datos comerciales de una variante de producto.
 *
 * <p>Permite modificar el nombre comercial de la variante, el precio de venta,
 * el costo de adquisición, la referencia de proveedor y el estado activo.
 * El código SKU es estrictamente inmutable para garantizar la trazabilidad del inventario
 * y la integridad referencial.</p>
 *
 * @param nombreVariante      Nombre comercial de la variante (obligatorio, máx. 100 chars).
 * @param precio              Precio de venta unitario (obligatorio, no negativo).
 * @param costo               Costo de adquisición (opcional, no negativo).
 * @param proveedorReferencia Referencia o código del proveedor (opcional, máx. 120 chars).
 * @param activo              Estado de disponibilidad/activación (obligatorio).
 */
public record VarianteUpdateRequest(
    @NotBlank(message = "El nombre de la variante es obligatorio.")
    @Size(max = 100, message = "El nombre de la variante no puede superar los 100 caracteres.")
    String nombreVariante,

    @NotNull(message = "El precio es obligatorio.")
    @DecimalMin(value = "0.0", inclusive = true, message = "El precio no puede ser negativo.")
    BigDecimal precio,

    @CampoProtegido("producto.precioCosto")
    @DecimalMin(value = "0.0", inclusive = true, message = "El costo no puede ser negativo.")
    BigDecimal costo,

    @Size(max = 120, message = "La referencia de proveedor no puede superar los 120 caracteres.")
    String proveedorReferencia,

    @NotNull(message = "El estado activo es obligatorio.")
    Boolean activo
) {
    public VarianteUpdateRequest(String nombreVariante, BigDecimal precio, Boolean activo) {
        this(nombreVariante, precio, BigDecimal.ZERO, null, activo);
    }

    public BigDecimal getCostoEfectivo() {
        return costo != null ? costo : BigDecimal.ZERO;
    }
}
