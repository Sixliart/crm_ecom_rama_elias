package com.saas.crm.dto.cliente;

import java.util.UUID;

public record ClientePerfilResponse(
        UUID id,
        String nombre,
        String email,
        String telefono,
        String direccion,
        String ciNit
) {}

