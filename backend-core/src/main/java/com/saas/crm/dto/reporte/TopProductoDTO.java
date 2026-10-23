package com.saas.crm.dto.reporte;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record TopProductoDTO(
        @JsonProperty("producto_id") String productoId,
        String nombre,
        @JsonProperty("cantidad_vendida") Long cantidadVendida,
        @JsonProperty("total_recaudado") BigDecimal totalRecaudado
) {}
