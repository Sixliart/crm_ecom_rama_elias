package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public record ClvRankingDTO(
        List<ClienteClvDTO> clientes,
        @JsonProperty("total_clientes") Integer totalClientes,
        @JsonProperty("clv_total") BigDecimal clvTotal,
        @JsonProperty("clv_promedio") BigDecimal clvPromedio
) {}
