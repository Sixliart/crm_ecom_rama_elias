package com.saas.crm.controller.ecommerce;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.ecommerce.*;
import com.saas.crm.dto.soporte.TicketPublicoCreateRequest;
import com.saas.crm.dto.soporte.TicketSoporteResponse;
import com.saas.crm.service.CarritoService;
import com.saas.crm.service.CheckoutService;
import com.saas.crm.service.SoporteService;
import com.saas.crm.service.TiendaPublicaService;
import com.saas.crm.security.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controlador REST público para la tienda online / e-commerce multi-tenant.
 * Accesible anónimamente sin autenticación previa mediante sessionToken.
 */
@RestController
@RequestMapping("/api/v1/tienda")
@RequiredArgsConstructor
@Slf4j
public class TiendaPublicaController {

    private final TiendaPublicaService tiendaPublicaService;
    private final CarritoService carritoService;
    private final CheckoutService checkoutService;
    private final SoporteService soporteService;

    /**
     * GET /api/v1/tienda/{slug}/info
     * Retorna datos de marca, logotipo, colores corporativos y moneda del tenant
     * por slug.
     */
    @GetMapping("/{slug}/info")
    public ResponseEntity<TenantPublicInfoResponse> obtenerInfoTenant(@PathVariable String slug) {
        log.info("Consulta pública de marca para slug: {}", slug);
        return ResponseEntity.ok(tiendaPublicaService.obtenerInfoTenant(slug));
    }

    /**
     * GET /api/v1/tienda/{slug}/rastreo?numeroPedido={codigo}&email={opcional}
     * Consulta pública de estado de orden y despacho logístico para clientes finales.
     */
    @GetMapping("/{slug}/rastreo")
    public ResponseEntity<RastreoPedidoPublicoResponse> rastrearPedido(
            @PathVariable String slug,
            @RequestParam(name = "numeroPedido") String numeroPedido,
            @RequestParam(name = "email", required = false) String email) {
        log.info("Consulta pública de rastreo en tienda '{}' para orden '{}'", slug, numeroPedido);
        return ResponseEntity.ok(tiendaPublicaService.rastrearPedido(slug, numeroPedido, email));
    }

    /**
     * POST /api/v1/tienda/{slug}/soporte/tickets
     * Registra un ticket o reclamo público asociado a un pedido de la tienda.
     */
    @PostMapping("/{slug}/soporte/tickets")
    public ResponseEntity<TicketSoporteResponse> crearTicketPublico(
            @PathVariable String slug,
            @Valid @RequestBody TicketPublicoCreateRequest request) {
        log.info("Creación pública de ticket en tienda '{}' para orden '{}'", slug, request.numeroPedido());
        return ResponseEntity.status(HttpStatus.CREATED).body(soporteService.crearTicketPublico(slug, request));
    }

    /**
     * GET /api/v1/tienda/{slug}/catalogo
     * Retorna el catálogo exclusivo de productos activos y stock de variantes para
     * el tenant por slug.
     */
    @GetMapping("/{slug}/catalogo")
    public ResponseEntity<java.util.List<CatalogoProductoResponse>> obtenerCatalogoPorSlug(
            @PathVariable String slug,
            @RequestParam(required = false) Integer sucursalId) {
        log.info("Consulta pública de catálogo por slug: {}, sucursalId: {}", slug, sucursalId);
        return ResponseEntity.ok(tiendaPublicaService.obtenerCatalogoProductos(slug, sucursalId));
    }

    /**
     * GET /api/v1/tienda/{slug}/sucursales
     * Retorna las sucursales físicas activas del tenant resuelto por slug.
     */
    @GetMapping("/{slug}/sucursales")
    public ResponseEntity<java.util.List<SucursalInfoResponse>> obtenerSucursalesPorSlug(@PathVariable String slug) {
        log.info("Consulta pública de sucursales para slug: {}", slug);
        return ResponseEntity.ok(tiendaPublicaService.obtenerSucursales(slug));
    }

    /**
     * GET /api/v1/tienda/catalogo/{subdominio}
     * Retorna información del comercio y su catálogo público con stock según
     * sucursal (compatibilidad retroactiva).
     */
    @GetMapping("/catalogo/{subdominio}")
    public ResponseEntity<TiendaPublicaInfoResponse> obtenerCatalogo(
            @PathVariable String subdominio,
            @RequestParam(required = false) Integer sucursalId) {
        log.info("Consulta pública de catálogo para subdominio: {}, sucursal: {}", subdominio, sucursalId);
        return ResponseEntity.ok(tiendaPublicaService.obtenerCatalogoPublico(subdominio, sucursalId));
    }

    /**
     * GET /api/v1/tienda/carrito o GET /api/v1/tienda/{slug}/carrito
     * Obtiene los ítems y totales del carrito del cliente o invitado para el tenant
     * indicado.
     */
    @GetMapping({ "/carrito", "/{slug}/carrito" })
    public ResponseEntity<CarritoResponse> obtenerCarrito(
            @PathVariable(name = "slug", required = false) String slug,
            @RequestHeader(value = "X-Session-Token", required = false) String sessionTokenHeader,
            @RequestParam(value = "sessionToken", required = false) String sessionTokenParam,
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @RequestParam(value = "subdominio", required = false) String subdominioParam,
            @RequestParam(value = "sucursalId", required = false) Integer sucursalId,
            @AuthenticationPrincipal Usuario usuarioAuth) {

        String token = resolveSessionToken(sessionTokenHeader, sessionTokenParam);
        Tenant tenant = resolveTenant(slug, subdominioHeader, subdominioParam, usuarioAuth);

        return ResponseEntity.ok(carritoService.obtenerCarrito(tenant.getId(), token, sucursalId));
    }

    /**
     * POST /api/v1/tienda/carrito/items o POST /api/v1/tienda/{slug}/carrito/items
     * Agrega un ítem o incrementa cantidad en la cesta de compra del tenant.
     */
    @PostMapping({ "/carrito/items", "/{slug}/carrito/items" })
    public ResponseEntity<CarritoResponse> agregarItem(
            @PathVariable(name = "slug", required = false) String slug,
            @RequestHeader(value = "X-Session-Token", required = false) String sessionTokenHeader,
            @RequestParam(value = "sessionToken", required = false) String sessionTokenParam,
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @RequestParam(value = "subdominio", required = false) String subdominioParam,
            @RequestParam(value = "sucursalId", required = false) Integer sucursalId,
            @Valid @RequestBody AgregarItemRequest request,
            @AuthenticationPrincipal Usuario usuarioAuth) {

        String token = resolveSessionToken(sessionTokenHeader, sessionTokenParam);
        Tenant tenant = resolveTenant(slug, subdominioHeader, subdominioParam, usuarioAuth);

        return ResponseEntity.ok(carritoService.agregarItem(tenant.getId(), token, usuarioAuth, request, sucursalId));
    }

    /**
     * PUT /api/v1/tienda/carrito/items/{itemId} o PUT
     * /api/v1/tienda/{slug}/carrito/items/{itemId}
     * Actualiza la cantidad de un ítem en la cesta.
     */
    @PutMapping({ "/carrito/items/{itemId}", "/{slug}/carrito/items/{itemId}" })
    public ResponseEntity<CarritoResponse> actualizarCantidad(
            @PathVariable(name = "slug", required = false) String slug,
            @RequestHeader(value = "X-Session-Token", required = false) String sessionTokenHeader,
            @RequestParam(value = "sessionToken", required = false) String sessionTokenParam,
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @RequestParam(value = "subdominio", required = false) String subdominioParam,
            @RequestParam(value = "sucursalId", required = false) Integer sucursalId,
            @PathVariable Long itemId,
            @Valid @RequestBody ActualizarCantidadRequest request,
            @AuthenticationPrincipal Usuario usuarioAuth) {

        String token = resolveSessionToken(sessionTokenHeader, sessionTokenParam);
        Tenant tenant = resolveTenant(slug, subdominioHeader, subdominioParam, usuarioAuth);

        return ResponseEntity
                .ok(carritoService.actualizarCantidad(tenant.getId(), token, itemId, request.cantidad(), sucursalId));
    }

    /**
     * DELETE /api/v1/tienda/carrito/items/{itemId} o DELETE
     * /api/v1/tienda/{slug}/carrito/items/{itemId}
     * Elimina un ítem específico de la cesta.
     */
    @DeleteMapping({ "/carrito/items/{itemId}", "/{slug}/carrito/items/{itemId}" })
    public ResponseEntity<CarritoResponse> eliminarItem(
            @PathVariable(name = "slug", required = false) String slug,
            @RequestHeader(value = "X-Session-Token", required = false) String sessionTokenHeader,
            @RequestParam(value = "sessionToken", required = false) String sessionTokenParam,
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @RequestParam(value = "subdominio", required = false) String subdominioParam,
            @RequestParam(value = "sucursalId", required = false) Integer sucursalId,
            @PathVariable Long itemId,
            @AuthenticationPrincipal Usuario usuarioAuth) {

        String token = resolveSessionToken(sessionTokenHeader, sessionTokenParam);
        Tenant tenant = resolveTenant(slug, subdominioHeader, subdominioParam, usuarioAuth);

        return ResponseEntity.ok(carritoService.eliminarItem(tenant.getId(), token, itemId, sucursalId));
    }

    /**
     * POST /api/v1/tienda/checkout o POST /api/v1/tienda/{slug}/checkout
     * Realiza la reserva concurrente de inventario y genera el pedido
     * PENDIENTE_PAGO.
     */
    @PostMapping({ "/checkout", "/{slug}/checkout" })
    public ResponseEntity<CheckoutResponse> realizarCheckout(
            @PathVariable(name = "slug", required = false) String slug,
            @RequestHeader(value = "X-Session-Token", required = false) String sessionTokenHeader,
            @RequestParam(value = "sessionToken", required = false) String sessionTokenParam,
            @RequestHeader(value = "X-Tenant-Subdomain", required = false) String subdominioHeader,
            @Valid @RequestBody CheckoutRequest request,
            @AuthenticationPrincipal Usuario usuarioAuth) {

        String token = resolveSessionToken(sessionTokenHeader, sessionTokenParam);
        if (token == null && request.sessionToken() != null) {
            token = request.sessionToken();
        }

        String subdominio = slug != null && !slug.isBlank()
                ? slug
                : (request.subdominio() != null && !request.subdominio().isBlank()
                        ? request.subdominio()
                        : subdominioHeader);

        Tenant tenant = resolveTenant(subdominio, null, null, usuarioAuth);

        try {
            TenantContext.setTenantId(tenant.getId());
            return ResponseEntity.ok(checkoutService.procesarCheckout(tenant.getId(), token, usuarioAuth, request));
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * POST /api/v1/tienda/checkout/{pedidoId}/simular-pago
     * Simulación inmediata de pago QR/Tarjeta para testeo interactivo del ciclo
     * completo.
     */
    @PostMapping({ "/checkout/{pedidoId}/simular-pago", "/{slug}/checkout/{pedidoId}/simular-pago" })
    public ResponseEntity<CheckoutResponse> simularPago(
            @PathVariable(name = "slug", required = false) String slug,
            @PathVariable UUID pedidoId,
            @RequestBody(required = false) ConfirmarPagoRequest request) {

        log.info("Simulando aprobación de pago para pedido {}", pedidoId);
        return ResponseEntity.ok(checkoutService.confirmarPagoSimulado(pedidoId));
    }

    private String resolveSessionToken(String header, String param) {
        if (header != null && !header.isBlank()) {
            return header.trim();
        }
        if (param != null && !param.isBlank()) {
            return param.trim();
        }
        return UUID.randomUUID().toString();
    }

    private Tenant resolveTenant(String slug, String subdominioHeader, String subdominioParam, Usuario usuarioAuth) {
        if (slug != null && !slug.isBlank()) {
            return tiendaPublicaService.resolverTenantPorSubdominio(slug);
        }
        if (usuarioAuth != null && usuarioAuth.getTenant() != null) {
            return usuarioAuth.getTenant();
        }
        String sub = subdominioHeader != null && !subdominioHeader.isBlank() ? subdominioHeader : subdominioParam;
        return tiendaPublicaService.resolverTenantPorSubdominio(sub);
    }
}
