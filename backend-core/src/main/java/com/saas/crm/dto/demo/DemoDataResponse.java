package com.saas.crm.dto.demo;

/**
 * Resumen de la operación de generación de datos sintéticos de demostración.
 */
public record DemoDataResponse(
        int pedidosGenerados,
        int detallesGenerados,
        int clientesGenerados,
        int leadsGenerados,
        long tiempoMs,
        String mensaje
) {}

