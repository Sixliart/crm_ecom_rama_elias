package com.saas.crm.service;

import com.saas.crm.domain.entity.PagoSuscripcionSaaS;
import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.payment.PaymentRequest;
import com.saas.crm.dto.payment.PaymentResult;
import com.saas.crm.dto.saas.UpgradePlanRequest;
import com.saas.crm.dto.saas.UpgradePlanResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PagoSuscripcionSaaSRepository;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.service.payment.PaymentGatewayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión de suscripciones y upgrade de planes SaaS.
 * <p>
 * Permite a los administradores de empresa (ROLE_ADMIN_EMPRESA) ampliar sus cuotas
 * y capacidades migrando a planes de mayor jerarquía.
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantSubscriptionService {

    private final TenantRepository tenantRepository;
    private final PlanSaaSRepository planSaaSRepository;
    private final PaymentGatewayService paymentGatewayService;
    private final PagoSuscripcionSaaSRepository pagoRepository;
    private final AuditoriaService auditoriaService;

    /**
     * Procesa la actualización (upgrade) de plan para el tenant correspondiente al usuario autenticado.
     *
     * @param usuario  usuario autenticado con rol ADMIN_EMPRESA
     * @param request  datos del nuevo plan y método de pago
     * @param ipOrigen dirección IP del cliente para registro de auditoría
     * @return {@link UpgradePlanResponse} con la confirmación de la transacción
     */
    @Transactional
    public UpgradePlanResponse upgradePlan(Usuario usuario, UpgradePlanRequest request, String ipOrigen) {
        if (usuario == null || usuario.getTenant() == null || usuario.getTenant().getId() == null) {
            throw new BadRequestException("El usuario autenticado no está vinculado a ninguna empresa.");
        }

        UUID tenantId = usuario.getTenant().getId();

        // 1. Cargar el tenant actual
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        PlanSaaS planActual = tenant.getPlanSaaS();

        // 2. Cargar y validar el nuevo plan
        PlanSaaS nuevoPlan = planSaaSRepository.findById(request.nuevoPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan SaaS no encontrado con ID: " + request.nuevoPlanId()));

        if (!Boolean.TRUE.equals(nuevoPlan.getActivo())) {
            throw new BadRequestException("El plan SaaS seleccionado no se encuentra activo.");
        }

        // 3. Validar jerarquía y precio superior
        if (planActual != null) {
            if (planActual.getId().equals(nuevoPlan.getId())) {
                throw new BadRequestException("La empresa ya se encuentra suscrita al plan: " + nuevoPlan.getNombre());
            }

            boolean precioSuperior = nuevoPlan.getPrecioMensual().compareTo(planActual.getPrecioMensual()) > 0;
            boolean jerarquiaSuperior = nuevoPlan.getId() > planActual.getId();

            if (!precioSuperior && !jerarquiaSuperior) {
                throw new BadRequestException(String.format(
                        "Solo se permite actualizar a un plan de categoría o precio superior al actual (%s).",
                        planActual.getNombre()
                ));
            }
        }

        // 4. Procesar el pago con la pasarela de pagos
        String metodoPago = request.metodoPago() != null ? request.metodoPago().toUpperCase() : "TARJETA";
        String refQR = request.referenciaQR() != null && !request.referenciaQR().isBlank()
                ? request.referenciaQR()
                : "UPG-QR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        PaymentRequest paymentRequest = new PaymentRequest(
                metodoPago,
                nuevoPlan.getPrecioMensual(),
                request.numeroTarjeta(),
                request.titular(),
                request.expiracion(),
                request.cvv(),
                refQR
        );

        PaymentResult paymentResult = paymentGatewayService.procesarPagoSuscripcion(paymentRequest);
        if (!paymentResult.exitoso()) {
            log.warn("[UpgradePlan] Pago rechazado para tenant={} | motivo={}", tenantId, paymentResult.mensaje());
            throw new BadRequestException("El pago de la suscripción fue rechazado: " + paymentResult.mensaje());
        }

        // 5. Actualizar la relación del tenant con el nuevo plan
        LocalDateTime ahora = LocalDateTime.now();
        tenant.setPlanSaaS(nuevoPlan);
        tenant.setEstadoSuscripcion("ACTIVO");

        // Extender el periodo de vencimiento en 30 días adicionales
        LocalDateTime nuevaFechaVencimiento = (tenant.getFechaVencimientoPlan() != null && tenant.getFechaVencimientoPlan().isAfter(ahora))
                ? tenant.getFechaVencimientoPlan().plusDays(30)
                : ahora.plusDays(30);
        tenant.setFechaVencimientoPlan(nuevaFechaVencimiento);

        Tenant tenantGuardado = tenantRepository.save(tenant);
        log.info("[UpgradePlan] Tenant={} actualizado exitosamente al plan={}", tenantId, nuevoPlan.getNombre());

        // 6. Registrar la transacción en pago_suscripcion_saas
        PagoSuscripcionSaaS pago = new PagoSuscripcionSaaS();
        pago.setTenant(tenantGuardado);
        pago.setPlanSaaS(nuevoPlan);
        pago.setMonto(nuevoPlan.getPrecioMensual());
        pago.setMetodoPago(metodoPago);
        pago.setTransaccionId(paymentResult.transaccionId());
        pago.setEstado("APROBADO");
        pagoRepository.save(pago);
        log.info("[UpgradePlan] Transacción de pago registrada con id={}", paymentResult.transaccionId());

        // 7. Registro de auditoría
        auditoriaService.registrarEvento(
                tenantId,
                usuario.getId(),
                "UPGRADE_PLAN",
                "TENANT",
                String.format("Actualización de plan a '%s' por un monto de $%s (Tx: %s)",
                        nuevoPlan.getNombre(), nuevoPlan.getPrecioMensual(), paymentResult.transaccionId()),
                ipOrigen
        );

        // 8. Retornar respuesta
        return new UpgradePlanResponse(
                nuevoPlan.getId(),
                nuevoPlan.getNombre(),
                nuevoPlan.getPrecioMensual(),
                tenantGuardado.getEstadoSuscripcion(),
                tenantGuardado.getFechaVencimientoPlan()
        );
    }
}
