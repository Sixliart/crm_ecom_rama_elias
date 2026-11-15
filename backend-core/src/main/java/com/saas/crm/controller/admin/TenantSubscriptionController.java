package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.saas.UpgradePlanRequest;
import com.saas.crm.dto.saas.UpgradePlanResponse;
import com.saas.crm.service.AuditoriaService;
import com.saas.crm.service.TenantSubscriptionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para la gestión de suscripciones y upgrade de planes del Tenant.
 * <p>
 * Protegido exclusivamente para el rol {@code ROLE_ADMIN_EMPRESA}.
 * El {@code tenantId} se resuelve estrictamente desde la sesión autenticada (@AuthenticationPrincipal),
 * garantizando el aislamiento Anti-IDOR.
 * </p>
 */
@RestController
@RequestMapping("/api/v1/admin/tenant")
@RequiredArgsConstructor
public class TenantSubscriptionController {

    private final TenantSubscriptionService tenantSubscriptionService;

    /**
     * POST /api/v1/admin/tenant/upgrade-plan
     *
     * <p>Permite al administrador de la empresa mejorar su plan contratado
     * cuando las cuotas de recursos alcancen el límite.</p>
     *
     * @param usuario     usuario autenticado inyectado por Spring Security
     * @param request     datos del nuevo plan y tarjeta o medio de pago
     * @param httpRequest objeto de petición HTTP para auditoría de IP
     * @return HTTP 200 con los detalles del plan actualizado
     */
    @PostMapping("/upgrade-plan")
    @PreAuthorize("hasRole('ADMIN_EMPRESA')")
    public ResponseEntity<UpgradePlanResponse> upgradePlan(
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody UpgradePlanRequest request,
            HttpServletRequest httpRequest) {
        String ip = AuditoriaService.extraerIpCliente(httpRequest);
        UpgradePlanResponse response = tenantSubscriptionService.upgradePlan(usuario, request, ip);
        return ResponseEntity.ok(response);
    }

    /** Sobrecarga para facilitar testing unitario e integración directa */
    public ResponseEntity<UpgradePlanResponse> upgradePlan(Usuario usuario, UpgradePlanRequest request) {
        return ResponseEntity.ok(tenantSubscriptionService.upgradePlan(usuario, request, null));
    }
}
