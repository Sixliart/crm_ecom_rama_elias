package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public record VentasRendimientoDTO(
        @JsonProperty("ventas_por_fecha") List<VentasPorFechaDTO> ventasPorFecha,
        @JsonProperty("ventas_por_sucursal") List<VentasPorSucursalDTO> ventasPorSucursal,
        @JsonProperty("top_productos") List<TopProductoDTO> topProductos,
        @JsonProperty("total_ventas_periodo") BigDecimal totalVentasPeriodo,
        @JsonProperty("total_pedidos_periodo") Long totalPedidosPeriodo
) {}
