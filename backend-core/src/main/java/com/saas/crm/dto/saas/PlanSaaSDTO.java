package com.saas.crm.dto.saas;

import java.math.BigDecimal;

/**
 * DTO de respuesta que representa un plan SaaS disponible en la plataforma con sus límites y suscripciones.
 */
public record PlanSaaSDTO(
        Integer id,
        String nombre,
        BigDecimal precioMensual,
        Integer limiteUsuarios,
        Integer limiteProductos,
        Integer limiteSucursales,
        Integer limiteConsultasIa,
        Boolean activo,
        Long cantidadTenants
) {
    public PlanSaaSDTO(Integer id, String nombre, BigDecimal precioMensual, Integer limiteUsuarios, Integer limiteProductos, Boolean activo) {
        this(id, nombre, precioMensual, limiteUsuarios, limiteProductos, 1, 500, activo, 0L);
    }
}
