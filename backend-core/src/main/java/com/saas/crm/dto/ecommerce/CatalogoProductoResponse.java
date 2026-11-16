package com.saas.crm.dto.ecommerce;

import java.util.List;
import java.util.UUID;

public record CatalogoProductoResponse(
        UUID id,
        String nombre,
        String descripcion,
        String categoriaNombre,
        String imagenUrl,
        List<CatalogoVarianteResponse> variantes
) {}
