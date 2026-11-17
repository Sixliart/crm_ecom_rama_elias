package com.saas.crm.dto.admin.cliente;

import java.math.BigDecimal;

/**
 * Resumen de indicadores clave (KPIs) del módulo de clientes.
 */
public record ClienteAdminEstadisticasResponse(
        long totalClientes,
        long clientesActivos,
        long clientesConCompras,
        BigDecimal totalFacturadoClientes,
        BigDecimal ticketPromedioGeneral
) {}
