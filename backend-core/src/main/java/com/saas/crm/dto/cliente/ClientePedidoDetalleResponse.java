package com.saas.crm.dto.cliente;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ClientePedidoDetalleResponse(
        UUID id,
        String numeroPedido,
        LocalDateTime fecha,
        BigDecimal total,
        String estado,
        String metodoPago,
        String modalidadEntrega,
        String direccionEntrega,
        String sucursalNombre,
        String guiaTracking,
        String transportista,
        List<ClientePedidoItemResponse> productos,
        List<ClientePedidoTimelineEventResponse> lineaDeTiempo
) {}

