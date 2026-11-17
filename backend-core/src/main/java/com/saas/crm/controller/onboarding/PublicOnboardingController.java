package com.saas.crm.controller.onboarding;

import com.saas.crm.dto.onboarding.EnviarCodigoVerificacionRequest;
import com.saas.crm.dto.onboarding.EstadoPagoQRResponse;
import com.saas.crm.dto.onboarding.IniciarPagoQRRequest;
import com.saas.crm.dto.onboarding.IniciarPagoQRResponse;
import com.saas.crm.dto.onboarding.OnboardingRequest;
import com.saas.crm.dto.onboarding.OnboardingResponse;
import com.saas.crm.dto.onboarding.ValidarCodigoVerificacionRequest;
import com.saas.crm.dto.onboarding.ValidarCodigoVerificacionResponse;
import com.saas.crm.dto.saas.PlanSaaSDTO;
import com.saas.crm.service.PlanSaaSService;
import com.saas.crm.service.email.EmailVerificationService;
import com.saas.crm.service.onboarding.OnboardingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controlador REST publico para el flujo de Onboarding Self-Service.
 * Todos los endpoints bajo /api/v1/public/** estan exentos de autenticacion JWT.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/public/onboarding")
@RequiredArgsConstructor
public class PublicOnboardingController {

    private final OnboardingService        onboardingService;
    private final PlanSaaSService          planSaaSService;
    private final EmailVerificationService emailVerificationService;

    /**
     * Envía un código OTP de 6 dígitos a la dirección de correo indicada a través de Mailtrap
     * antes de permitir la selección de planes y cobro.
     */
    @PostMapping("/enviar-codigo-verificacion")
    public ResponseEntity<ValidarCodigoVerificacionResponse> enviarCodigoVerificacion(
            @Valid @RequestBody EnviarCodigoVerificacionRequest request) {
        log.info("[PublicOnboarding] POST /enviar-codigo-verificacion | email={} subdominio={}",
                request.email(), request.subdominio());
        ValidarCodigoVerificacionResponse response = emailVerificationService.enviarCodigoPreOnboarding(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Valida el código de verificación ingresado por el usuario en el paso 2 del wizard.
     */
    @PostMapping("/validar-codigo-verificacion")
    public ResponseEntity<ValidarCodigoVerificacionResponse> validarCodigoVerificacion(
            @Valid @RequestBody ValidarCodigoVerificacionRequest request) {
        log.info("[PublicOnboarding] POST /validar-codigo-verificacion | email={}", request.email());
        ValidarCodigoVerificacionResponse response = emailVerificationService.validarCodigoPreOnboarding(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Registra una nueva empresa inquilina y procesa el cobro inicial.
     *
     * @return HTTP 201 Created con datos del tenant y transaccion de pago
     */
    @PostMapping("/register")
    public ResponseEntity<OnboardingResponse> registrarEmpresa(
            @Valid @RequestBody OnboardingRequest request) {
        log.info("[PublicOnboarding] POST /register | subdominio={}", request.subdominio());
        OnboardingResponse response = onboardingService.registrarEmpresaYAdmin(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Devuelve la lista de planes SaaS activos con precios y limites.
     *
     * @return HTTP 200 OK con lista de planes
     */
    @GetMapping("/planes")
    public ResponseEntity<List<PlanSaaSDTO>> listarPlanesPublicos() {
        log.info("[PublicOnboarding] GET /planes");
        return ResponseEntity.ok(planSaaSService.listarPlanesActivos());
    }

    /**
     * Inicia una sesión de pago asíncrono con código QR para el onboarding público.
     *
     * @param request datos del nuevo tenant y credenciales de administrador
     * @return HTTP 201 Created con datos de la sesión QR y payload para renderizado
     */
    @PostMapping("/qr-iniciar")
    public ResponseEntity<IniciarPagoQRResponse> iniciarPagoQR(
            @Valid @RequestBody IniciarPagoQRRequest request) {
        log.info("[PublicOnboarding] POST /qr-iniciar | subdominio={}", request.subdominio());
        IniciarPagoQRResponse response = onboardingService.iniciarSesionPagoQR(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Consulta el estado de una sesión de pago QR (soporte de polling para frontend).
     *
     * @param txId identificador único de la transacción / sesión QR
     * @return HTTP 200 OK con el estado actual (PENDIENTE, EXPIRADO, APROBADO)
     */
    @GetMapping("/qr-status/{txId}")
    public ResponseEntity<EstadoPagoQRResponse> verificarEstadoQR(
            @PathVariable UUID txId) {
        log.debug("[PublicOnboarding] GET /qr-status/{}", txId);
        EstadoPagoQRResponse response = onboardingService.verificarEstadoPagoQR(txId);
        return ResponseEntity.ok(response);
    }

    /**
     * Confirma remotamente el pago QR desde el celular del cliente.
     *
     * @param txId identificador único de la sesión QR escaneada
     * @return HTTP 200 OK con la respuesta de onboarding y datos del tenant activado
     */
    @PostMapping("/qr-confirmar-movil/{txId}")
    public ResponseEntity<OnboardingResponse> confirmarPagoQRMovil(
            @PathVariable UUID txId) {
        log.info("[PublicOnboarding] POST /qr-confirmar-movil/{}", txId);
        OnboardingResponse response = onboardingService.confirmarPagoQRMovil(txId);
        return ResponseEntity.ok(response);
    }
}