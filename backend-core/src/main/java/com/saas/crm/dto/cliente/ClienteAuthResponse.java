package com.saas.crm.dto.cliente;

import java.util.UUID;

public record ClienteAuthResponse(
        String token,
        UUID id,
        String nombre,
        String email,
        String telefono,
        String direccion,
        UUID tenantId,
        String slug
) {}

