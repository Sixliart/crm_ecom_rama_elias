package com.saas.crm.dto.tenant;

import com.saas.crm.domain.entity.Tenant;

import java.util.UUID;

/**
 * DTO de respuesta para la configuración corporativa del Tenant.
 */
public record TenantConfigResponse(
        UUID id,
        String nombreComercial,
        String subdominio,
        String logoUrl,
        String colorPrimario,
        String colorSecundario,
        String moneda,
        String zonaHoraria,
        String idioma
) {
    public static TenantConfigResponse fromEntity(Tenant tenant) {
        return new TenantConfigResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                tenant.getLogoUrl(),
                tenant.getColorPrimario(),
                tenant.getColorSecundario(),
                tenant.getMoneda(),
                tenant.getZonaHoraria(),
                tenant.getIdioma()
        );
    }
}
