package com.saas.crm.controller.publico;

import com.saas.crm.dto.email.ReenviarVerificacionRequest;
import com.saas.crm.dto.email.VerificacionEmailResponse;
import com.saas.crm.service.email.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/public/auth")
@RequiredArgsConstructor
public class PublicEmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    /**
     * Endpoint público para verificar la dirección de correo electrónico mediante el token enviado.
     * Ejemplo: GET /api/v1/public/auth/verify-email?token=abc123xyz
     */
    @GetMapping("/verify-email")
    public ResponseEntity<VerificacionEmailResponse> verificarEmail(
            @RequestParam("token") String token) {
        log.info("[PublicEmailVerificationController] Solicitud de verificación con token: {}", token);
        VerificacionEmailResponse response = emailVerificationService.verificarToken(token);
        return ResponseEntity.ok(response);
    }

    /**
     * Endpoint público para reenviar el enlace de verificación a un correo pendiente.
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<VerificacionEmailResponse> reenviarVerificacion(
            @Valid @RequestBody ReenviarVerificacionRequest request) {
        log.info("[PublicEmailVerificationController] Solicitud de reenvío de verificación para: {}", request.email());
        VerificacionEmailResponse response = emailVerificationService.reenviarVerificacion(request.email());
        return ResponseEntity.ok(response);
    }
}

