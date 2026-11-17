package com.saas.crm.dto.pedido;

public record EnvioUpdateRequest(
        String estadoEnvio,
        String numeroGuia,
        String transportista,
        String notasLogistica
) {}

