package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.admin.cliente.*;
import com.saas.crm.service.ClienteAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controlador REST para la administración y visualización integral de Clientes.
 * Expone endpoints para clientes del portal de compradores, tienda en línea y ventas en punto de venta.
 *
 * <p>Base URL: {@code /api/v1/admin/clientes}</p>
 */
@RestController
@RequestMapping("/api/v1/admin/clientes")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
public class ClienteAdminController {

    private final ClienteAdminService clienteAdminService;

    /**
     * Lista todos los clientes con métricas consolidadas de compras y filtros de búsqueda.
     *
     * <p>GET {@code /api/v1/admin/clientes?search=...&filtro=...}</p>
     */
    @GetMapping
    public ResponseEntity<List<ClienteAdminListResponse>> listarClientes(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "TODOS") String filtro) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(clienteAdminService.listarClientes(resolvedTenantId, search, filtro));
    }

    /**
     * Retorna indicadores clave de rendimiento (KPIs) del módulo de clientes.
     *
     * <p>GET {@code /api/v1/admin/clientes/estadisticas}</p>
     */
    @GetMapping("/estadisticas")
    public ResponseEntity<ClienteAdminEstadisticasResponse> obtenerEstadisticas(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(clienteAdminService.obtenerEstadisticas(resolvedTenantId));
    }

    /**
     * Consulta el perfil detallado de un cliente con su historial de pedidos y productos comprados.
     *
     * <p>GET {@code /api/v1/admin/clientes/{id}}</p>
     */
    @GetMapping("/{id}")
    public ResponseEntity<ClienteAdminDetailResponse> obtenerDetalleCliente(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        return ResponseEntity.ok(clienteAdminService.obtenerClientePorId(resolvedTenantId, id));
    }

    /**
     * Registra un cliente de forma manual desde el panel de administración.
     *
     * <p>POST {@code /api/v1/admin/clientes}</p>
     */
    @PostMapping
    public ResponseEntity<ClienteAdminListResponse> crearCliente(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody ClienteAdminCreateRequest request) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        ClienteAdminListResponse creado = clienteAdminService.crearCliente(resolvedTenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    /**
     * Actualiza los datos de un cliente existente.
     *
     * <p>PUT {@code /api/v1/admin/clientes/{id}}</p>
     */
    @PutMapping("/{id}")
    public ResponseEntity<ClienteAdminListResponse> actualizarCliente(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody ClienteAdminUpdateRequest request) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        ClienteAdminListResponse actualizado = clienteAdminService.actualizarCliente(resolvedTenantId, id, request);
        return ResponseEntity.ok(actualizado);
    }

    /**
     * Activa o desactiva a un cliente.
     *
     * <p>PATCH {@code /api/v1/admin/clientes/{id}/estado?activo=true|false}</p>
     */
    @PatchMapping("/{id}/estado")
    public ResponseEntity<Map<String, Object>> cambiarEstado(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam boolean activo,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        clienteAdminService.cambiarEstado(resolvedTenantId, id, activo);
        return ResponseEntity.ok(Map.of(
                "mensaje", activo ? "Cliente activado exitosamente." : "Cliente desactivado exitosamente.",
                "activo", activo
        ));
    }

    /**
     * Elimina o desactiva un cliente según tenga compras históricas registradas.
     *
     * <p>DELETE {@code /api/v1/admin/clientes/{id}}</p>
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> eliminarCliente(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable UUID id,
            @RequestParam(required = false) UUID tenantId) {

        UUID resolvedTenantId = clienteAdminService.resolverTenantId(usuarioAuth, tenantId);
        clienteAdminService.eliminarCliente(resolvedTenantId, id);
        return ResponseEntity.ok(Map.of("mensaje", "Cliente eliminado o archivado exitosamente."));
    }
}
