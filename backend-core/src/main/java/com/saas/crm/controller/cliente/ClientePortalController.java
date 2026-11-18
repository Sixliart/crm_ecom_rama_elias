package com.saas.crm.controller.cliente;

import com.saas.crm.dto.cliente.*;
import com.saas.crm.dto.soporte.TicketSoporteResponse;
import com.saas.crm.security.TenantContext;
import com.saas.crm.service.ClientePortalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/cliente", "/api/v1/cliente"})
@RequiredArgsConstructor
@Slf4j
public class ClientePortalController {

    private final ClientePortalService clientePortalService;

    private UUID resolverTenantId() {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof com.saas.crm.domain.entity.Cliente c && c.getTenant() != null) {
                tenantId = c.getTenant().getId();
                TenantContext.setTenantId(tenantId);
            }
        }
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión de cliente inválida o expirada.");
        }
        return tenantId;
    }

    private UUID resolverClienteId() {
        UUID clienteId = TenantContext.getUserId();
        if (clienteId == null) {
            org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof com.saas.crm.domain.entity.Cliente c && c.getId() != null) {
                clienteId = c.getId();
                TenantContext.setUserId(clienteId);
            }
        }
        if (clienteId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión de cliente inválida o expirada.");
        }
        return clienteId;
    }

    /**
     * GET /api/cliente/me
     * Retorna los datos y dirección del cliente autenticado.
     */
    @GetMapping("/me")
    public ResponseEntity<ClientePerfilResponse> obtenerMiPerfil() {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();
        return ResponseEntity.ok(clientePortalService.obtenerPerfil(tenantId, clienteId));
    }

    /**
     * PUT /api/cliente/me
     * Actualiza datos personales y dirección del cliente autenticado.
     */
    @PutMapping("/me")
    public ResponseEntity<ClientePerfilResponse> actualizarMiPerfil(@Valid @RequestBody ClienteActualizarPerfilRequest request) {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();
        return ResponseEntity.ok(clientePortalService.actualizarPerfil(tenantId, clienteId, request));
    }

    /**
     * GET /api/cliente/pedidos
     * Retorna el historial de compras del cliente autenticado con paginación y filtro por estado.
     */
    @GetMapping("/pedidos")
    public ResponseEntity<PageResponse<ClientePedidoResumenResponse>> listarMisPedidos(
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(clientePortalService.listarPedidosCliente(tenantId, clienteId, estado, pageable));
    }

    /**
     * GET /api/cliente/pedidos/{id}
     * Detalle completo del pedido: artículos, entrega, pago y línea de tiempo.
     * Seguridad: un cliente solo puede ver SUS pedidos.
     */
    @GetMapping("/pedidos/{id}")
    public ResponseEntity<ClientePedidoDetalleResponse> obtenerDetallePedido(@PathVariable UUID id) {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();
        return ResponseEntity.ok(clientePortalService.obtenerDetallePedido(tenantId, clienteId, id));
    }

    /**
     * GET /api/cliente/tickets
     * Retorna el historial de tickets de soporte e incidencias levantados por el cliente autenticado.
     */
    @GetMapping("/tickets")
    public ResponseEntity<List<TicketSoporteResponse>> listarMisTickets() {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();
        return ResponseEntity.ok(clientePortalService.listarTicketsCliente(tenantId, clienteId));
    }

    /**
     * POST /api/cliente/tickets
     * Registra un nuevo reclamo o ticket de soporte para el cliente autenticado.
     */
    @PostMapping("/tickets")
    public ResponseEntity<TicketSoporteResponse> crearTicketCliente(@Valid @RequestBody TicketClienteCreateRequest request) {
        UUID tenantId = resolverTenantId();
        UUID clienteId = resolverClienteId();
        return ResponseEntity.status(HttpStatus.CREATED).body(clientePortalService.crearTicketCliente(tenantId, clienteId, request));
    }
}

