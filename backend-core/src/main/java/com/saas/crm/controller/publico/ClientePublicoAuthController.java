package com.saas.crm.controller.publico;

import com.saas.crm.dto.cliente.ClienteAuthResponse;
import com.saas.crm.dto.cliente.LoginClienteRequest;
import com.saas.crm.dto.cliente.RegistroClienteRequest;
import com.saas.crm.service.ClientePortalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({
        "/api/public/tiendas/{slug}/clientes",
        "/api/v1/public/tiendas/{slug}/clientes",
        "/api/v1/tienda/{slug}/clientes"
})
@RequiredArgsConstructor
@Slf4j
public class ClientePublicoAuthController {

    private final ClientePortalService clientePortalService;

    /**
     * POST /api/public/tiendas/{slug}/clientes/registro
     * Registra un nuevo cliente para la tienda indicada por slug.
     */
    @PostMapping("/registro")
    public ResponseEntity<ClienteAuthResponse> registrarCliente(
            @PathVariable String slug,
            @Valid @RequestBody RegistroClienteRequest request) {
        log.info("Solicitud de registro de cliente para tienda '{}', email: {}", slug, request.email());
        ClienteAuthResponse response = clientePortalService.registrarCliente(slug, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * POST /api/public/tiendas/{slug}/clientes/login
     * Autentica al cliente con email y contraseña en la tienda indicada por slug.
     */
    @PostMapping("/login")
    public ResponseEntity<ClienteAuthResponse> loginCliente(
            @PathVariable String slug,
            @Valid @RequestBody LoginClienteRequest request) {
        log.info("Intento de login de cliente en tienda '{}', email: {}", slug, request.email());
        ClienteAuthResponse response = clientePortalService.loginCliente(slug, request);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/public/tiendas/{slug}/clientes/resend-verification
     * Reenvía el correo de verificación para un cliente registrado en la tienda.
     */
    @PostMapping("/resend-verification")
    public ResponseEntity<com.saas.crm.dto.email.VerificacionEmailResponse> reenviarVerificacionCliente(
            @PathVariable String slug,
            @Valid @RequestBody com.saas.crm.dto.email.ReenviarVerificacionRequest request) {
        log.info("Solicitud de reenvío de verificación para cliente '{}' en tienda '{}'", request.email(), slug);
        com.saas.crm.dto.email.VerificacionEmailResponse response = clientePortalService.reenviarVerificacionCliente(slug, request.email());
        return ResponseEntity.ok(response);
    }
}

