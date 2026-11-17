package com.saas.crm.dto.pedido;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PedidoDetailResponse(
        UUID id,
        String numeroPedido,
        UUID clienteId,
        String clienteNombre,
        @CampoProtegido("cliente.email")
        String clienteEmail,
        String clienteCiNit,
        @CampoProtegido("cliente.telefono")
        String clienteTelefono,
        Integer sucursalId,
        String sucursalNombre,
        UUID vendedorId,
        String vendedorNombre,
        String metodoPago,
        BigDecimal total,
        String estado,
        LocalDateTime createdAt,
        List<PedidoDetalleItemResponse> detalles,
        String nombreComprador,
        @CampoProtegido("cliente.email")
        String emailComprador,
        @CampoProtegido("cliente.telefono")
        String telefonoComprador,
        String ciNitComprador,
        UUID envioId,
        String estadoEnvio,
        String numeroGuia,
        String transportista,
        String direccionEntrega,
        String modalidadEntrega,
        LocalDateTime fechaActualizacion,
        @CampoProtegido("venta.utilidad")
        BigDecimal utilidad
) {
    public PedidoDetailResponse(
            UUID id,
            String numeroPedido,
            UUID clienteId,
            String clienteNombre,
            String clienteEmail,
            String clienteCiNit,
            String clienteTelefono,
            Integer sucursalId,
            String sucursalNombre,
            UUID vendedorId,
            String vendedorNombre,
            String metodoPago,
            BigDecimal total,
            String estado,
            LocalDateTime createdAt,
            List<PedidoDetalleItemResponse> detalles,
            String nombreComprador,
            String emailComprador,
            String telefonoComprador,
            String ciNitComprador
    ) {
        this(id, numeroPedido, clienteId, clienteNombre, clienteEmail, clienteCiNit, clienteTelefono,
                sucursalId, sucursalNombre, vendedorId, vendedorNombre, metodoPago, total, estado,
                createdAt, detalles, nombreComprador, emailComprador, telefonoComprador, ciNitComprador,
                null, null, null, null, null, null, null, null);
    }

    public PedidoDetailResponse(
            UUID id,
            String numeroPedido,
            UUID clienteId,
            String clienteNombre,
            String clienteEmail,
            String clienteCiNit,
            String clienteTelefono,
            Integer sucursalId,
            String sucursalNombre,
            UUID vendedorId,
            String vendedorNombre,
            String metodoPago,
            BigDecimal total,
            String estado,
            LocalDateTime createdAt,
            List<PedidoDetalleItemResponse> detalles,
            String nombreComprador,
            String emailComprador,
            String telefonoComprador,
            String ciNitComprador,
            UUID envioId,
            String estadoEnvio,
            String numeroGuia,
            String transportista,
            String direccionEntrega,
            String modalidadEntrega,
            LocalDateTime fechaActualizacion
    ) {
        this(id, numeroPedido, clienteId, clienteNombre, clienteEmail, clienteCiNit, clienteTelefono,
                sucursalId, sucursalNombre, vendedorId, vendedorNombre, metodoPago, total, estado,
                createdAt, detalles, nombreComprador, emailComprador, telefonoComprador, ciNitComprador,
                envioId, estadoEnvio, numeroGuia, transportista, direccionEntrega, modalidadEntrega, fechaActualizacion, null);
    }
}
