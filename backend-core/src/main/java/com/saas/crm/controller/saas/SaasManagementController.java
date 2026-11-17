package com.saas.crm.controller.saas;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.saas.PagoSaaSResponse;
import com.saas.crm.dto.saas.SaasDashboardMetricasResponse;
import com.saas.crm.dto.saas.SimularPagoSaaSRequest;
import com.saas.crm.service.SaasBillingService;
import com.saas.crm.service.SaasDashboardService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador REST para la gestión integral y métricas ejecutivas del negocio SaaS.
 * Restringido exclusivamente al rol ROLE_SUPER_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/saas")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SaasManagementController {

    private final SaasDashboardService saasDashboardService;
    private final SaasBillingService saasBillingService;

    /**
     * Retorna las métricas ejecutivas consolidadas del negocio SaaS (MRR, churn, distribución por plan, cobros).
     */
    @GetMapping("/dashboard/metricas")
    public ResponseEntity<SaasDashboardMetricasResponse> obtenerMetricasSaaS() {
        return ResponseEntity.ok(saasDashboardService.obtenerMetricasSaaS());
    }

    /**
     * Retorna el historial cronológico de cobros y facturación de suscripciones por tenant.
     */
    @GetMapping("/facturacion")
    public ResponseEntity<List<PagoSaaSResponse>> listarFacturacion() {
        return ResponseEntity.ok(saasBillingService.listarHistorialPagos());
    }

    /**
     * Simula o registra manualmente un cobro de suscripción para un tenant.
     */
    @PostMapping("/facturacion/simular")
    public ResponseEntity<PagoSaaSResponse> simularPago(
            @Valid @RequestBody SimularPagoSaaSRequest request,
            @AuthenticationPrincipal Usuario usuarioAuth,
            HttpServletRequest httpRequest) {
        PagoSaaSResponse response = saasBillingService.simularPago(
                request,
                usuarioAuth != null ? usuarioAuth.getId() : null,
                httpRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

