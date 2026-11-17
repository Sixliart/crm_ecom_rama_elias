package com.saas.crm.dto.crm;

import com.saas.crm.security.campo.CampoProtegido;

import java.util.UUID;

/**
 * Respuesta inmutable con la representación pública de un Cliente.
 *
 * @param id                  Identificador único del cliente.
 * @param razonSocialONombre  Nombre o razón social del cliente.
 * @param ciNit               CI o NIT del cliente.
 * @param email               Email de contacto (puede ser null).
 * @param telefono            Teléfono de contacto (puede ser null).
 */
public record ClienteResponse(
        UUID id,
        String razonSocialONombre,
        @CampoProtegido("cliente.ciNit")
        String ciNit,
        @CampoProtegido("cliente.email")
        String email,
        @CampoProtegido("cliente.telefono")
        String telefono
) {
    public ClienteResponse(UUID id, String razonSocialONombre, String ciNit, String email) {
        this(id, razonSocialONombre, ciNit, email, null);
    }
}
