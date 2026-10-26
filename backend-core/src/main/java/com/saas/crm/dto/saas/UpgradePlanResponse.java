package com.saas.crm.dto.saas;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO de respuesta para la confirmación de upgrade de plan SaaS.
 *
 * @param planId             identificador del nuevo plan asignado
 * @param nombrePlan         nombre del nuevo plan contratado
 * @param nuevoMonto         precio mensual del nuevo plan
 * @param estadoSuscripcion  estado actualizado de la suscripción (ej: ACTIVO)
 * @param fechaVencimiento   fecha de vencimiento del nuevo periodo de suscripción
 */
public record UpgradePlanResponse(
        Integer planId,
        String nombrePlan,
        BigDecimal nuevoMonto,
        String estadoSuscripcion,
        LocalDateTime fechaVencimiento
) {}
