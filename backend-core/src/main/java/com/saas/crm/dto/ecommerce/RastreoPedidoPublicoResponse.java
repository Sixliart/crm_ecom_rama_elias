package com.saas.crm.dto.ecommerce;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RastreoPedidoPublicoResponse(
        String numeroPedido,
        String estadoPedido,
        LocalDateTime fechaCreacion,
        String modalidadEntrega,
        String estadoEnvio,
        String numeroGuia,
        String transportista,
        String sucursalRetiroNombre,
        List<RastreoItemResponse> items,
        BigDecimal total,
        String moneda
) {}

