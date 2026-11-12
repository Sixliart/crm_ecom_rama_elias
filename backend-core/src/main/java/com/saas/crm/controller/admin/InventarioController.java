package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.inventario.MovimientoInventarioResponse;
import com.saas.crm.dto.inventario.TransferenciaLoteRequest;
import com.saas.crm.dto.inventario.TransferenciaStockRequest;
import com.saas.crm.dto.inventario.TransferenciaStockResponse;
import com.saas.crm.service.KardexService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Controlador REST para el historial de movimientos de inventario (Kardex)
 * y la ejecución de transferencias atómicas entre sucursales.
 */
@RestController
@RequestMapping("/api/v1/admin/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final KardexService kardexService;

    /**
     * Lista de forma paginada y filtrable los movimientos históricos de inventario.
     *
     * <p>GET {@code /api/v1/admin/inventario/kardex}</p>
     *
     * @param usuarioAuth    Usuario autenticado
     * @param sucursalId     ID opcional de la sucursal
     * @param varianteId     UUID opcional de la variante de producto
     * @param tipoMovimiento Tipo de movimiento opcional
     * @param tenantId       Tenant ID opcional para SuperAdmin
     * @param pageable       Paginación y ordenamiento
     * @return Página de {@link MovimientoInventarioResponse}
     */
    @GetMapping("/kardex")
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'VENDEDOR', 'SUPER_ADMIN')")
    public ResponseEntity<Page<MovimientoInventarioResponse>> listarKardex(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) Integer sucursalId,
            @RequestParam(required = false) UUID varianteId,
            @RequestParam(required = false) String tipoMovimiento,
            @RequestParam(required = false) UUID tenantId,
            @PageableDefault(size = 15, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        UUID resolvedTenantId = resolverTenantId(usuarioAuth, tenantId);
        Page<MovimientoInventarioResponse> pagina = kardexService.listarMovimientos(
                resolvedTenantId, sucursalId, varianteId, tipoMovimiento, pageable
        );
        return ResponseEntity.ok(pagina);
    }

    /**
     * Ejecuta una transferencia atómica de unidades entre dos sucursales.
     *
     * <p>POST {@code /api/v1/admin/inventario/transferencias}</p>
     *
     * @param usuarioAuth Usuario autenticado
     * @param tenantId    Tenant ID opcional para SuperAdmin
     * @param request     Detalle de la transferencia
     * @return {@link TransferenciaStockResponse}
     */
    @PostMapping("/transferencias")
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN', 'VENDEDOR')")
    public ResponseEntity<TransferenciaStockResponse> transferirStock(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody TransferenciaStockRequest request
    ) {
        UUID resolvedTenantId = resolverTenantId(usuarioAuth, tenantId);
        TransferenciaStockResponse response = kardexService.transferirStock(resolvedTenantId, usuarioAuth, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Ejecuta una transferencia atómica de un lote de productos entre dos sucursales.
     *
     * <p>POST {@code /api/v1/admin/inventario/transferencias/lote}</p>
     *
     * @param usuarioAuth Usuario autenticado
     * @param tenantId    Tenant ID opcional para SuperAdmin
     * @param request     Detalle del lote a transferir
     * @return {@link TransferenciaStockResponse}
     */
    @PostMapping("/transferencias/lote")
    @PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN', 'VENDEDOR')")
    public ResponseEntity<TransferenciaStockResponse> transferirStockLote(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @RequestParam(required = false) UUID tenantId,
            @Valid @RequestBody TransferenciaLoteRequest request
    ) {
        UUID resolvedTenantId = resolverTenantId(usuarioAuth, tenantId);
        TransferenciaStockResponse response = kardexService.transferirStock(resolvedTenantId, usuarioAuth, request);
        return ResponseEntity.ok(response);
    }

    private UUID resolverTenantId(Usuario usuarioAuth, UUID tenantIdOverride) {
        if (tenantIdOverride != null) {
            return tenantIdOverride;
        }
        if (usuarioAuth != null && usuarioAuth.getTenant() != null) {
            return usuarioAuth.getTenant().getId();
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "No se pudo resolver el Tenant ID del usuario en sesión ni se especificó un tenantId válido."
        );
    }
}

