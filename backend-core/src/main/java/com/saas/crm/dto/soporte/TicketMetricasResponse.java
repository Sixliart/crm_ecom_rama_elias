package com.saas.crm.dto.soporte;

/**
 * Métricas agregadas de tickets para el encabezado del panel administrativo de soporte.
 */
public record TicketMetricasResponse(
        long total,
        long abiertos,
        long enProceso,
        long resueltos
) {}

