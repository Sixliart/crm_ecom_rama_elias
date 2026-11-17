package com.saas.crm.dto.saas;

import java.math.BigDecimal;
import java.util.List;

/**
 * Métrica consolidada del negocio SaaS para visualización del SuperAdmin.
 */
public record SaasDashboardMetricasResponse(
        BigDecimal mrr,
        BigDecimal mrrAnterior,
        Double crecimientoMrrPorcentaje,
        long totalTenants,
        long tenantsActivos,
        long tenantsNuevosMes,
        long tenantsCancelados,
        double tasaChurn,
        List<TenantPorPlanDTO> tenantsPorPlan,
        List<SuscripcionPorVencerDTO> suscripcionesPorVencer,
        List<MrrHistoricoMesDTO> mrrHistorico6Meses
) {}

