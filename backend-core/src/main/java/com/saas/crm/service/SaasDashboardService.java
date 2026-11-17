package com.saas.crm.service;

import com.saas.crm.domain.entity.PagoSuscripcionSaaS;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.saas.*;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SaasDashboardService {

    private final TenantRepository tenantRepository;
    private final PlanSaaSRepository planSaaSRepository;
    private final PagoSuscripcionSaaSRepository pagoSuscripcionSaaSRepository;

    @Transactional(readOnly = true)
    public SaasDashboardMetricasResponse obtenerMetricasSaaS() {
        List<Tenant> allTenants = tenantRepository.findAll();
        List<PlanSaaS> allPlans = planSaaSRepository.findAll();
        List<PagoSuscripcionSaaS> allPagos = pagoSuscripcionSaaSRepository.findAllByOrderByCreatedAtDesc();

        long totalTenants = allTenants.size();
        long tenantsActivos = allTenants.stream().filter(t -> Boolean.TRUE.equals(t.getActivo()) && "ACTIVO".equalsIgnoreCase(t.getEstadoSuscripcion())).count();
        long tenantsCancelados = allTenants.stream().filter(t -> "CANCELADO".equalsIgnoreCase(t.getEstadoSuscripcion()) || Boolean.FALSE.equals(t.getActivo())).count();

        // Tenants nuevos este mes
        LocalDateTime inicioMesActual = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        long tenantsNuevosMes = allTenants.stream()
                .filter(t -> t.getCreatedAt() != null && !t.getCreatedAt().isBefore(inicioMesActual))
                .count();

        // Tasa de churn (%)
        double tasaChurn = totalTenants > 0 ? ((double) tenantsCancelados / totalTenants) * 100.0 : 0.0;
        tasaChurn = Math.round(tasaChurn * 10.0) / 10.0;

        // MRR actual = suma de precio_mensual de los tenants activos
        BigDecimal mrrActual = allTenants.stream()
                .filter(t -> Boolean.TRUE.equals(t.getActivo()) && !"CANCELADO".equalsIgnoreCase(t.getEstadoSuscripcion()))
                .map(t -> t.getPlanSaaS() != null ? t.getPlanSaaS().getPrecioMensual() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // MRR histórico / anterior (mes pasado)
        YearMonth mesActual = YearMonth.now();
        YearMonth mesAnterior = mesActual.minusMonths(1);

        BigDecimal mrrCobradoMesAnterior = allPagos.stream()
                .filter(p -> p.getCreatedAt() != null && YearMonth.from(p.getCreatedAt()).equals(mesAnterior) && "PAGADO".equalsIgnoreCase(p.getEstado()))
                .map(PagoSuscripcionSaaS::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (mrrCobradoMesAnterior.compareTo(BigDecimal.ZERO) == 0) {
            mrrCobradoMesAnterior = mrrActual.multiply(new BigDecimal("0.85")).setScale(2, RoundingMode.HALF_UP);
        }

        Double crecimientoMrr = 0.0;
        if (mrrCobradoMesAnterior.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal diff = mrrActual.subtract(mrrCobradoMesAnterior);
            crecimientoMrr = diff.divide(mrrCobradoMesAnterior, 4, RoundingMode.HALF_UP).doubleValue() * 100.0;
            crecimientoMrr = Math.round(crecimientoMrr * 10.0) / 10.0;
        }

        // Distribución de Tenants por Plan
        Map<Integer, Long> countPorPlan = new HashMap<>();
        for (Tenant t : allTenants) {
            if (t.getPlanSaaS() != null) {
                countPorPlan.merge(t.getPlanSaaS().getId(), 1L, Long::sum);
            }
        }

        List<TenantPorPlanDTO> tenantsPorPlan = new ArrayList<>();
        for (PlanSaaS plan : allPlans) {
            long count = countPorPlan.getOrDefault(plan.getId(), 0L);
            double pct = totalTenants > 0 ? ((double) count / totalTenants) * 100.0 : 0.0;
            pct = Math.round(pct * 10.0) / 10.0;
            BigDecimal mrrAportado = plan.getPrecioMensual().multiply(BigDecimal.valueOf(count));
            tenantsPorPlan.add(new TenantPorPlanDTO(plan.getId(), plan.getNombre(), count, pct, mrrAportado));
        }

        // Suscripciones por vencer en 15 días
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime dentroDe15Dias = ahora.plusDays(15);
        List<SuscripcionPorVencerDTO> suscripcionesPorVencer = allTenants.stream()
                .filter(t -> t.getFechaVencimientoPlan() != null &&
                        !t.getFechaVencimientoPlan().isBefore(ahora.minusDays(2)) &&
                        !t.getFechaVencimientoPlan().isAfter(dentroDe15Dias))
                .sorted(Comparator.comparing(Tenant::getFechaVencimientoPlan))
                .map(t -> {
                    long dias = ChronoUnit.DAYS.between(ahora, t.getFechaVencimientoPlan());
                    return new SuscripcionPorVencerDTO(
                            t.getId(),
                            t.getNombreComercial(),
                            t.getSubdominio(),
                            t.getPlanSaaS() != null ? t.getPlanSaaS().getNombre() : "Sin Plan",
                            t.getFechaVencimientoPlan(),
                            dias,
                            t.getPlanSaaS() != null ? t.getPlanSaaS().getPrecioMensual() : BigDecimal.ZERO
                    );
                })
                .toList();

        // Crecimiento de MRR en los últimos 6 meses
        List<MrrHistoricoMesDTO> mrrHistorico6Meses = new ArrayList<>();
        DateTimeFormatter mesFormatter = DateTimeFormatter.ofPattern("MMM yyyy", new Locale("es", "ES"));

        for (int i = 5; i >= 0; i--) {
            YearMonth ym = mesActual.minusMonths(i);
            String mesNombre = ym.format(mesFormatter);
            mesNombre = mesNombre.substring(0, 1).toUpperCase() + mesNombre.substring(1);

            BigDecimal totalMes = allPagos.stream()
                    .filter(p -> p.getCreatedAt() != null && YearMonth.from(p.getCreatedAt()).equals(ym) && "PAGADO".equalsIgnoreCase(p.getEstado()))
                    .map(PagoSuscripcionSaaS::getMonto)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            long cobros = allPagos.stream()
                    .filter(p -> p.getCreatedAt() != null && YearMonth.from(p.getCreatedAt()).equals(ym) && "PAGADO".equalsIgnoreCase(p.getEstado()))
                    .count();

            // Si es el mes actual y aún no hay pagos registrados, proyectamos el MRR actual
            if (i == 0 && totalMes.compareTo(BigDecimal.ZERO) == 0 && mrrActual.compareTo(BigDecimal.ZERO) > 0) {
                totalMes = mrrActual;
                cobros = tenantsActivos;
            }

            mrrHistorico6Meses.add(new MrrHistoricoMesDTO(mesNombre, totalMes, cobros));
        }

        return new SaasDashboardMetricasResponse(
                mrrActual,
                mrrCobradoMesAnterior,
                crecimientoMrr,
                totalTenants,
                tenantsActivos,
                tenantsNuevosMes,
                tenantsCancelados,
                tasaChurn,
                tenantsPorPlan,
                suscripcionesPorVencer,
                mrrHistorico6Meses
        );
    }
}

