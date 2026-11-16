package com.saas.crm.dto.admin.cliente;

import com.saas.crm.security.campo.CampoProtegido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * DTO para la lista de clientes en el panel de administración (/admin/clientes).
 */
public record ClienteAdminListResponse(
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
        LocalDateTime fechaUltimaCompra,
        Boolean activo,
        String origen,
        LocalDateTime createdAt
) {}
