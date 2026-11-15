package com.saas.crm.dto.ecommerce;

import java.util.List;
import java.util.UUID;

public record TiendaPublicaInfoResponse(
        UUID tenantId,
        String subdominio,
        String nombreComercial,
        String logoUrl,
        String moneda,
        String colorPrimario,
        List<SucursalInfoResponse> sucursales,
        List<CatalogoProductoResponse> productos
) {}
