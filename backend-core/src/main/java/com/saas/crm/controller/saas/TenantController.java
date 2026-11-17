package com.saas.crm.controller.saas;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.saas.TenantCreateRequest;
import com.saas.crm.dto.saas.TenantResponse;
import com.saas.crm.service.AuditoriaService;
import com.saas.crm.service.TenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controlador REST para la gestión de Tenants (empresas inquilinas).
 * Base URL: {@code /api/v1/tenants}
 * <p>Todos los endpoints están restringidos al rol {@code ROLE_SUPER_ADMIN}.</p>
 */
@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class TenantController {

    private final TenantService tenantService;

    /**
     * GET /api/v1/tenants
     * <p>Lista todas las empresas registradas en la plataforma.</p>
     *
     * @return HTTP 200 con lista de {@link TenantResponse}
     */
    @GetMapping
    public ResponseEntity<List<TenantResponse>> listarTenants() {
        return ResponseEntity.ok(tenantService.listarTodos());
    }

    /**
     * POST /api/v1/tenants
     * <p>Da de alta una nueva empresa asignándole subdominio único y plan SaaS.</p>
     *
     * @param request payload validado con los datos del nuevo tenant
     * @return HTTP 201 con el {@link TenantResponse} del tenant creado
     */
    @PostMapping
    public ResponseEntity<TenantResponse> crearTenant(@Valid @RequestBody TenantCreateRequest request) {
        TenantResponse created = tenantService.crearTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * DELETE /api/v1/tenants/{id}
     * <p>Elimina permanentemente una empresa inquilina y todos sus datos en cascada integral.</p>
     *
     * @param id identificador UUID del tenant a eliminar
     * @param usuarioAuth usuario SuperAdmin autenticado
     * @param httpRequest petición HTTP para extracción de IP de auditoría
     * @return HTTP 204 No Content
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarTenant(
            @PathVariable UUID id,
            @AuthenticationPrincipal Usuario usuarioAuth,
            jakarta.servlet.http.HttpServletRequest httpRequest) {

        String ip = AuditoriaService.extraerIpCliente(httpRequest);
        tenantService.eliminarTenantYDatos(id, usuarioAuth != null ? usuarioAuth.getId() : null, ip);
        return ResponseEntity.noContent().build();
    }

    /**
     * PATCH /api/v1/tenants/{id}/estado
     * <p>Permite suspender, reactivar o modificar el estado de suscripción del tenant.</p>
     */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<TenantResponse> cambiarEstado(
            @PathVariable UUID id,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Boolean activo,
            @AuthenticationPrincipal Usuario usuarioAuth,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        String ip = AuditoriaService.extraerIpCliente(httpRequest);
        TenantResponse updated = tenantService.cambiarEstado(
                id,
                estado,
                activo,
                usuarioAuth != null ? usuarioAuth.getId() : null,
                ip
        );
        return ResponseEntity.ok(updated);
    }

    /**
     * PUT /api/v1/tenants/{id}/plan
     * <p>Permite cambiar el plan comercial asignado al tenant.</p>
     */
    @PutMapping("/{id}/plan")
    public ResponseEntity<TenantResponse> cambiarPlan(
            @PathVariable UUID id,
            @Valid @RequestBody com.saas.crm.dto.saas.CambiarPlanTenantRequest request,
            @AuthenticationPrincipal Usuario usuarioAuth,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        String ip = AuditoriaService.extraerIpCliente(httpRequest);
        TenantResponse updated = tenantService.cambiarPlan(
                id,
                request.planSaaSId(),
                request.diasVigenciaAdicionales(),
                usuarioAuth != null ? usuarioAuth.getId() : null,
                ip
        );
        return ResponseEntity.ok(updated);
    }
}
