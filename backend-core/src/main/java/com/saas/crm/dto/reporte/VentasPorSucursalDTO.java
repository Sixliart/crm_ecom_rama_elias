package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record VentasPorSucursalDTO(
        @JsonProperty("sucursal_id") Integer sucursalId,
        @JsonProperty("sucursal_nombre") String sucursalNombre,
        @JsonProperty("total_ventas") BigDecimal totalVentas,
        @JsonProperty("cantidad_pedidos") Long cantidadPedidos
) {}
