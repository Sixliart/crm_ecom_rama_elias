package com.saas.crm.dto.admin.cliente;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Detalle completo de un cliente con su historial de compras en el panel administrativo.
 */
public record ClienteAdminDetailResponse(
        UUID id,
        String razonSocialONombre,
        @CampoProtegido("cliente.ciNit")
        String ciNit,
        @CampoProtegido("cliente.email")
        String email,
        @CampoProtegido("cliente.telefono")
        String telefono,
        String direccion,
        BigDecimal clvAcumulado,
        long totalPedidos,
        BigDecimal ticketPromedio,
        LocalDateTime fechaUltimaCompra,
        Boolean activo,
        String origen,
        boolean tienePortalAuth,
        LocalDateTime createdAt,
        List<ClienteAdminPedidoItemResponse> pedidos
) {}
