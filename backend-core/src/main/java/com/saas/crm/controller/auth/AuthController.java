package com.saas.crm.controller.auth;

import com.saas.crm.dto.auth.AuthResponse;
import com.saas.crm.dto.auth.LoginRequest;
import com.saas.crm.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controlador REST para el flujo de autenticación.
 * No requiere estar autenticado para acceder al endpoint /login.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Autentica al usuario con email y contraseña.
     * Delega la lógica de negocio al {@link AuthService} auditado con Spring AOP.
     *
     * @param request DTO con email y password (validado con Bean Validation)
     * @return 200 OK con AuthResponse, o 401 Unauthorized si las credenciales fallan
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            return ResponseEntity.ok(response);
        } catch (ResponseStatusException ex) {
            return ResponseEntity.status(ex.getStatusCode()).build();
        }
    }
}
