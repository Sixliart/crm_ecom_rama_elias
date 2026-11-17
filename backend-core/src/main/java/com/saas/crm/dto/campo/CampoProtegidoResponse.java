package com.saas.crm.dto.campo;

public record CampoProtegidoResponse(
        String clave,
        String recurso,
        String etiqueta,
        Boolean sensible
) {}

