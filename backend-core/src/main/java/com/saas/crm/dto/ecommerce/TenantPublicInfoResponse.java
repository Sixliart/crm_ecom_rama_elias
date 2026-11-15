package com.saas.crm.dto.ecommerce;

import java.util.UUID;

/**
 * DTO de respuesta pública con los datos de marca e identidad visual de la tienda inquilina.
 */
public record TenantPublicInfoResponse(
        UUID tenantId,
        String nombreComercial,
        String subdominio,
        String logoUrl,
        String colorPrimario,
        String colorSecundario,
        String moneda
) {}
