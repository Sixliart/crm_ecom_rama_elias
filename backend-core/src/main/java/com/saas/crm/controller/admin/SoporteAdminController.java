package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.soporte.*;
import com.saas.crm.service.SoporteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controlador administrativo para la gestión de tickets de soporte y postventa.
 */
@RestController
@RequestMapping("/api/v1/admin/soporte")
@RequiredArgsConstructor
@Slf4j
public class SoporteAdminController {

    private final SoporteService soporteService;

    /**
     * GET /api/v1/admin/soporte/tickets
     * Lista paginada y filtrable de tickets por estado, prioridad y búsqueda textual.
     */
    @GetMapping("/tickets")
    public ResponseEntity<Page<TicketSoporteResponse>> listarTickets(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String prioridad,
            @RequestParam(required = false) String busqueda,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        UUID resolvedTenantId = soporteService.resolverTenantId(usuarioAuth, tenantId);
        Page<TicketSoporteResponse> resultado = soporteService.listarTickets(
                resolvedTenantId, estado, prioridad, busqueda, pageable);
        return ResponseEntity.ok(resultado);
    }

    /**
     * GET /api/v1/admin/soporte/tickets/{id}
     * Detalle completo de un ticket específico.
     */
    @GetMapping("/tickets/{id}")
    public ResponseEntity<TicketSoporteResponse> obtenerTicket(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @PathVariable UUID id) {

        UUID resolvedTenantId = soporteService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(soporteService.obtenerTicketPorId(resolvedTenantId, id));
    }

    /**
     * POST /api/v1/admin/soporte/tickets
     * Creación interna de un ticket desde backoffice o detalle de pedido.
     */
    @PostMapping("/tickets")
    public ResponseEntity<TicketSoporteResponse> crearTicket(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody TicketAdminCreateRequest request) {

        UUID resolvedTenantId = soporteService.resolverTenantId(usuarioAuth, tenantId);
        TicketSoporteResponse creado = soporteService.crearTicketAdmin(resolvedTenantId, usuarioAuth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    /**
     * PATCH /api/v1/admin/soporte/tickets/{id}
     * Actualiza estado, prioridad, agente asignado y resolución de un ticket.
     */
    @PatchMapping("/tickets/{id}")
    public ResponseEntity<TicketSoporteResponse> actualizarTicket(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @PathVariable UUID id,
            @Valid @RequestBody TicketUpdateRequest request) {

        UUID resolvedTenantId = soporteService.resolverTenantId(usuarioAuth, tenantId);
        TicketSoporteResponse actualizado = soporteService.actualizarTicket(resolvedTenantId, id, request);
        return ResponseEntity.ok(actualizado);
    }

    /**
     * GET /api/v1/admin/soporte/metricas
     * Resumen de contadores de tickets por estado para widgets KPI.
     */
    @GetMapping("/metricas")
    public ResponseEntity<TicketMetricasResponse> obtenerMetricas(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = soporteService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(soporteService.obtenerMetricas(resolvedTenantId));
    }
}

