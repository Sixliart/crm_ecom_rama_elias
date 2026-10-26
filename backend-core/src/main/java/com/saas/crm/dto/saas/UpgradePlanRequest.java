package com.saas.crm.dto.saas;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * DTO para la solicitud de actualización (upgrade) de plan SaaS
 * por parte del Administrador de la Empresa cliente.
 */
public record UpgradePlanRequest(
        @NotNull(message = "El nuevo plan es obligatorio")
        Integer nuevoPlanId,

        @NotBlank(message = "El método de pago es obligatorio")
        String metodoPago,

        String numeroTarjeta,
        String titular,
        String expiracion,
        String cvv,
        String referenciaQR
) {
    /**
     * Constructor sobrecargado para soportar el contrato estricto de 6 parámetros
     * requerido por el requerimiento de negocio.
     */
    public UpgradePlanRequest(
            Integer nuevoPlanId,
            String metodoPago,
            String numeroTarjeta,
            String titular,
            String expiracion,
            String cvv) {
        this(nuevoPlanId, metodoPago, numeroTarjeta, titular, expiracion, cvv, null);
    }
}
