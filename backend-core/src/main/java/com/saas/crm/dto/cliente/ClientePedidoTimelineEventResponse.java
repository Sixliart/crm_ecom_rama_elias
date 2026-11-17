package com.saas.crm.dto.cliente;

import java.time.LocalDateTime;

public record ClientePedidoTimelineEventResponse(
        String estado,
        String titulo,
        String descripcion,
        LocalDateTime fecha,
        boolean completado,
        boolean actual
) {}

