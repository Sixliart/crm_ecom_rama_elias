package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/**
 * DTO para la respuesta de KPIs ejecutivos del mes.
 */
public record KpiResumenDTO(
        @JsonProperty("total_facturado_mes") BigDecimal totalFacturadoMes,
        @JsonProperty("pedidos_totales") Long pedidosTotales,
        @JsonProperty("leads_activos") Long leadsActivos,
        @JsonProperty("tasa_conversion_global") Double tasaConversionGlobal,
        @JsonProperty("clientes_totales") Long clientesTotales,
        @JsonProperty("ticket_promedio") BigDecimal ticketPromedio
) {}
