package com.saas.crm.dto.reporte;

public record CrmFunnelEtapaDTO(
        String estado,
        Long conteo,
        Double porcentaje
) {}
