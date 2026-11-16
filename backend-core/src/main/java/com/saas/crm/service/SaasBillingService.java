package com.saas.crm.service;

import com.saas.crm.domain.entity.PagoSuscripcionSaaS;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.saas.PagoSaaSResponse;
import com.saas.crm.dto.saas.SimularPagoSaaSRequest;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SaasBillingService {

    private final PagoSuscripcionSaaSRepository pagoSuscripcionSaaSRepository;
    private final TenantRepository tenantRepository;
    private final PlanSaaSRepository planSaaSRepository;
    private final AuditoriaService auditoriaService;

    @Transactional(readOnly = true)
    public List<PagoSaaSResponse> listarHistorialPagos() {
        return pagoSuscripcionSaaSRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public PagoSaaSResponse simularPago(SimularPagoSaaSRequest request, UUID usuarioId, String ipOrigen) {
        Tenant tenant = tenantRepository.findById(request.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + request.tenantId()));

        PlanSaaS plan = null;
        if (request.planId() != null) {
            plan = planSaaSRepository.findById(request.planId()).orElse(null);
        }
        if (plan == null) {
            plan = tenant.getPlanSaaS();
        }

        String metodo = request.metodoPago() != null ? request.metodoPago() : "QR_ESTATICO";
        String estado = request.estado() != null ? request.estado().toUpperCase() : "PAGADO";
        String txId = "TX-SIM-" + System.currentTimeMillis();

        PagoSuscripcionSaaS pago = new PagoSuscripcionSaaS();
        pago.setTenant(tenant);
        pago.setPlanSaaS(plan);
        pago.setMonto(request.monto());
        pago.setMetodoPago(metodo);
        pago.setTransaccionId(txId);
        pago.setEstado(estado);
        pago.setCreatedAt(LocalDateTime.now());

        PagoSuscripcionSaaS guardado = pagoSuscripcionSaaSRepository.save(pago);

        // Si el pago es exitoso, extender la suscripción del tenant
        if ("PAGADO".equalsIgnoreCase(estado)) {
            int meses = request.mesesExtender() != null && request.mesesExtender() > 0 ? request.mesesExtender() : 1;
            LocalDateTime base = tenant.getFechaVencimientoPlan() != null && tenant.getFechaVencimientoPlan().isAfter(LocalDateTime.now())
                    ? tenant.getFechaVencimientoPlan()
                    : LocalDateTime.now();
            tenant.setFechaVencimientoPlan(base.plusMonths(meses));
            tenant.setEstadoSuscripcion("ACTIVO");
            tenant.setActivo(true);
            tenantRepository.save(tenant);
        }

        auditoriaService.registrarEvento(
                tenant.getId(),
                usuarioId,
                "SIMULAR_PAGO_SUSCRIPCION",
                "SAAS_BILLING",
                "Registro simulado de cobro de suscripción: monto=" + request.monto() + " metodo=" + metodo + " estado=" + estado,
                ipOrigen
        );

        log.info("Pago de suscripción simulado ID {} para tenant {}", guardado.getId(), tenant.getNombreComercial());
        return mapToResponse(guardado);
    }

    private PagoSaaSResponse mapToResponse(PagoSuscripcionSaaS p) {
        return new PagoSaaSResponse(
                p.getId(),
                p.getTenant() != null ? p.getTenant().getId() : null,
                p.getTenant() != null ? p.getTenant().getNombreComercial() : "Desconocido",
                p.getTenant() != null ? p.getTenant().getSubdominio() : "-",
                p.getPlanSaaS() != null ? p.getPlanSaaS().getNombre() : "Sin Plan",
                p.getMonto(),
                p.getMetodoPago(),
                p.getTransaccionId(),
                p.getEstado(),
                p.getCreatedAt()
        );
    }
}

