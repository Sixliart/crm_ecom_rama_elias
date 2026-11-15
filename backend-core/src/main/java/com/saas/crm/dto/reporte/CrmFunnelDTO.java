package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record CrmFunnelDTO(
        List<CrmFunnelEtapaDTO> funnel,
        @JsonProperty("total_leads") Long totalLeads,
        @JsonProperty("leads_convertidos") Long leadsConvertidos,
        @JsonProperty("tasa_conversion") Double tasaConversion
) {}
