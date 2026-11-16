package com.saas.crm.dto.cliente;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record ClientePedidoResumenResponse(
        UUID id,
        String numeroPedido,
        LocalDateTime fecha,
        BigDecimal total,
        String estado,
        String metodoPago,
        String modalidadEntrega,
        int cantidadItems
) {}

