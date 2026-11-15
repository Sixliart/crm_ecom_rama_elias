package com.saas.crm.dto.ecommerce;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CheckoutRequest(
        String subdominio,

        @NotNull(message = "La sucursal de origen/despacho es obligatoria.")
        Integer sucursalId,

        @NotBlank(message = "El nombre del cliente es obligatorio.")
        String nombreCliente,

        @NotBlank(message = "El correo electrónico del cliente es obligatorio.")
        @Email(message = "El formato del correo electrónico no es válido.")
        String emailCliente,

        @NotBlank(message = "El teléfono del cliente es obligatorio.")
        String telefonoCliente,

        String ciNitCliente,

        @NotBlank(message = "La modalidad de envío es obligatoria (RETIRO_SUCURSAL o DELIVERY_DOMICILIO).")
        String modalidadEnvio,

        String direccionDestino,

        @NotBlank(message = "El método de pago es obligatorio (QR, TARJETA, TRANSFERENCIA, EFECTIVO).")
        String metodoPago,

        String sessionToken,

        BigDecimal total,

        BigDecimal montoTotal
) {
    public CheckoutRequest(
            String subdominio,
            Integer sucursalId,
            String nombreCliente,
            String emailCliente,
            String telefonoCliente,
            String ciNitCliente,
            String modalidadEnvio,
            String direccionDestino,
            String metodoPago,
            String sessionToken
    ) {
        this(subdominio, sucursalId, nombreCliente, emailCliente, telefonoCliente, ciNitCliente, modalidadEnvio, direccionDestino, metodoPago, sessionToken, null, null);
    }
}
