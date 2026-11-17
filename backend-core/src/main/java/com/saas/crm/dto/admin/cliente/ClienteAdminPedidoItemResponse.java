package com.saas.crm.dto.admin.cliente;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Resumen de una orden en el historial de compras del cliente.
 */
public record ClienteAdminPedidoItemResponse(
        UUID id,
        String numeroPedido,
        BigDecimal total,
        String estado,
        String metodoPago,
        String canalOrigen,
        String sucursalNombre,
        LocalDateTime createdAt,
        int cantidadItems,
        String productosResumen
) {}
