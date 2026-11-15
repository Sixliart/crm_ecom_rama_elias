package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.pedido.EnvioUpdateRequest;
import com.saas.crm.dto.pedido.PedidoCreateRequest;
import com.saas.crm.dto.pedido.PedidoDetailResponse;
import com.saas.crm.dto.pedido.PedidoListResponse;
import com.saas.crm.service.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Controlador REST para el Módulo de Ventas & Pedidos.
 *
 * <p>Base URL: {@code /api/v1/admin/pedidos}</p>
 * <p>Acceso permitido a roles {@code ADMIN_EMPRESA}, {@code VENDEDOR} y {@code SUPER_ADMIN}.</p>
 */
@RestController
@RequestMapping("/api/v1/admin/pedidos")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
public class PedidoController {

    private final PedidoService pedidoService;

    /**
     * Lista todas las órdenes del tenant autenticado con orden cronológico descendente.
     *
     * <p>GET {@code /api/v1/admin/pedidos}</p>
     */
    @GetMapping
    public ResponseEntity<List<PedidoListResponse>> listarPedidos(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = pedidoService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(pedidoService.listarPedidos(resolvedTenantId));
    }

    /**
     * Retorna el detalle completo de una orden específica por su ID.
     *
     * <p>GET {@code /api/v1/admin/pedidos/{id}}</p>
     */
    @GetMapping("/{id}")
    public ResponseEntity<PedidoDetailResponse> obtenerDetallePedido(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = pedidoService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(pedidoService.obtenerPedidoPorId(resolvedTenantId, id));
    }

    /**
     * Registra un nuevo pedido / venta de mostrador transaccional.
     *
     * <p>POST {@code /api/v1/admin/pedidos}</p>
     */
    @PostMapping
    public ResponseEntity<PedidoDetailResponse> crearPedido(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody PedidoCreateRequest request) {

        UUID resolvedTenantId = pedidoService.resolverTenantId(usuarioAuth, tenantId);
        PedidoDetailResponse creado = pedidoService.crearPedido(resolvedTenantId, usuarioAuth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    /**
     * Anula/Cancela un pedido y revierte el inventario físico y CLV correspondientes.
     *
     * <p>PATCH {@code /api/v1/admin/pedidos/{id}/cancelar}</p>
     */
    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN')")
    public ResponseEntity<PedidoDetailResponse> cancelarPedido(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = pedidoService.resolverTenantId(usuarioAuth, tenantId);
        PedidoDetailResponse cancelado = pedidoService.cancelarPedido(resolvedTenantId, id);
        return ResponseEntity.ok(cancelado);
    }

    /**
     * Actualiza el estado y datos logísticos de despacho de un pedido.
     *
     * <p>PATCH {@code /api/v1/admin/pedidos/{id}/envio}</p>
     */
    @PatchMapping("/{id}/envio")
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
    public ResponseEntity<PedidoDetailResponse> actualizarEnvio(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId,
            @RequestBody EnvioUpdateRequest request) {

        UUID resolvedTenantId = pedidoService.resolverTenantId(usuarioAuth, tenantId);
        PedidoDetailResponse actualizado = pedidoService.actualizarEnvio(resolvedTenantId, id, request);
        return ResponseEntity.ok(actualizado);
    }
}
