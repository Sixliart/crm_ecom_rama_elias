package com.saas.crm.dto.pedido;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PedidoListResponse(
        UUID id,
        String numeroPedido,
        UUID clienteId,
        String clienteNombre,
        @CampoProtegido("cliente.email")
        String clienteEmail,
        Integer sucursalId,
        String sucursalNombre,
        UUID vendedorId,
        String vendedorNombre,
        String metodoPago,
        BigDecimal total,
        String estado,
        LocalDateTime createdAt,
        String nombreComprador,
        @CampoProtegido("cliente.email")
        String emailComprador,
        @CampoProtegido("cliente.telefono")
        String telefonoComprador,
        String ciNitComprador,
        String estadoEnvio,
        @CampoProtegido("venta.utilidad")
        BigDecimal utilidad
) {
    public PedidoListResponse(
            UUID id,
            String numeroPedido,
            UUID clienteId,
            String clienteNombre,
            String clienteEmail,
            Integer sucursalId,
            String sucursalNombre,
            UUID vendedorId,
            String vendedorNombre,
            String metodoPago,
            BigDecimal total,
            String estado,
            LocalDateTime createdAt,
            String nombreComprador,
            String emailComprador,
            String telefonoComprador,
            String ciNitComprador,
            String estadoEnvio
    ) {
        this(id, numeroPedido, clienteId, clienteNombre, clienteEmail, sucursalId, sucursalNombre,
                vendedorId, vendedorNombre, metodoPago, total, estado, createdAt,
                nombreComprador, emailComprador, telefonoComprador, ciNitComprador, estadoEnvio, null);
    }

    public PedidoListResponse(
            UUID id,
            String numeroPedido,
            UUID clienteId,
            String clienteNombre,
            String clienteEmail,
            Integer sucursalId,
            String sucursalNombre,
            UUID vendedorId,
            String vendedorNombre,
            String metodoPago,
            BigDecimal total,
            String estado,
            LocalDateTime createdAt,
            String nombreComprador,
            String emailComprador,
            String telefonoComprador,
            String ciNitComprador
    ) {
        this(id, numeroPedido, clienteId, clienteNombre, clienteEmail, sucursalId, sucursalNombre,
                vendedorId, vendedorNombre, metodoPago, total, estado, createdAt,
                nombreComprador, emailComprador, telefonoComprador, ciNitComprador, null, null);
    }
}
