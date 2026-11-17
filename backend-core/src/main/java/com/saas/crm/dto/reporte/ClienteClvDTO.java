package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record ClienteClvDTO(
        @JsonProperty("cliente_id") String clienteId,
        @JsonProperty("razon_social") String razonSocial,
        @JsonProperty("ci_nit") String ciNit,
        String email,
        @JsonProperty("clv_acumulado") BigDecimal clvAcumulado,
        @JsonProperty("total_ordenes") Long totalOrdenes,
        @JsonProperty("ticket_promedio") BigDecimal ticketPromedio
) {}
