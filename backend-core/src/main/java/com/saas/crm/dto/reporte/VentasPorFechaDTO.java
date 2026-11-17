package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record VentasPorFechaDTO(
        String fecha,
        @JsonProperty("total_ventas") BigDecimal totalVentas,
        @JsonProperty("cantidad_pedidos") Long cantidadPedidos
) {}
