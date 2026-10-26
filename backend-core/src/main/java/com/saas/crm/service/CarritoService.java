package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.ecommerce.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CarritoService {

    private final CarritoRepository carritoRepository;
    private final CarritoItemRepository carritoItemRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final TenantRepository tenantRepository;

    /**
     * Obtiene el carrito activo o lo crea si no existe aún para el sessionToken / tenant.
     */
    @Transactional
    public Carrito obtenerOCrearCarrito(UUID tenantId, String sessionToken, Usuario usuarioAuth) {
        if (sessionToken == null || sessionToken.isBlank()) {
            throw new BadRequestException("El sessionToken es obligatorio para gestionar el carrito.");
        }

        return carritoRepository.findByTenantIdAndSessionToken(tenantId, sessionToken)
                .orElseGet(() -> {
                    Tenant tenant = tenantRepository.findById(tenantId)
                            .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado"));
                    Carrito nuevo = new Carrito();
                    nuevo.setTenant(tenant);
                    nuevo.setSessionToken(sessionToken);
                    if (usuarioAuth != null) {
                        nuevo.setUsuarioCliente(usuarioAuth);
                    }
                    return carritoRepository.save(nuevo);
                });
    }

    /**
     * Retorna la representación DTO del carrito con cálculo de subtotales y stock.
     */
    @Transactional(readOnly = true)
    public CarritoResponse obtenerCarrito(UUID tenantId, String sessionToken, Integer sucursalId) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return new CarritoResponse(null, sessionToken, Collections.emptyList(), BigDecimal.ZERO, 0);
        }

        Optional<Carrito> carritoOpt = carritoRepository.findByTenantIdAndSessionToken(tenantId, sessionToken);
        if (carritoOpt.isEmpty()) {
            return new CarritoResponse(null, sessionToken, Collections.emptyList(), BigDecimal.ZERO, 0);
        }

        Carrito carrito = carritoOpt.get();
        List<CarritoItem> items = carritoItemRepository.findByCarritoId(carrito.getId());
        return mapToResponse(carrito, items, sucursalId);
    }

    /**
     * Añade una variante al carrito. Si ya existe, suma la cantidad solicitada.
     */
    @Transactional
    public CarritoResponse agregarItem(UUID tenantId, String sessionToken, Usuario usuarioAuth, AgregarItemRequest request, Integer sucursalId) {
        Carrito carrito = obtenerOCrearCarrito(tenantId, sessionToken, usuarioAuth);

        VarianteProducto variante = varianteProductoRepository.findByIdAndTenantId(request.varianteId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("La variante seleccionada no existe o no pertenece a la tienda."));

        if (!Boolean.TRUE.equals(variante.getActivo())) {
            throw new BadRequestException("El producto seleccionado no está disponible para la venta.");
        }

        Optional<CarritoItem> itemExistente = carritoItemRepository.findByCarritoIdAndVarianteProductoId(carrito.getId(), variante.getId());

        if (itemExistente.isPresent()) {
            CarritoItem item = itemExistente.get();
            item.setCantidad(item.getCantidad() + request.cantidad());
            item.setPrecioUnitario(variante.getPrecio());
            carritoItemRepository.save(item);
        } else {
            CarritoItem nuevoItem = new CarritoItem();
            nuevoItem.setCarrito(carrito);
            nuevoItem.setVarianteProducto(variante);
            nuevoItem.setCantidad(request.cantidad());
            nuevoItem.setPrecioUnitario(variante.getPrecio());
            carritoItemRepository.save(nuevoItem);
        }

        List<CarritoItem> itemsActuales = carritoItemRepository.findByCarritoId(carrito.getId());
        return mapToResponse(carrito, itemsActuales, sucursalId);
    }

    /**
     * Actualiza la cantidad de un ítem existente en el carrito.
     */
    @Transactional
    public CarritoResponse actualizarCantidad(UUID tenantId, String sessionToken, Long itemId, int cantidad, Integer sucursalId) {
        Carrito carrito = carritoRepository.findByTenantIdAndSessionToken(tenantId, sessionToken)
                .orElseThrow(() -> new ResourceNotFoundException("Carrito no encontrado."));

        CarritoItem item = carritoItemRepository.findById(itemId)
                .filter(i -> i.getCarrito().getId().equals(carrito.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ítem no encontrado en su cesta de compra."));

        if (cantidad <= 0) {
            carritoItemRepository.delete(item);
        } else {
            item.setCantidad(cantidad);
            carritoItemRepository.save(item);
        }

        List<CarritoItem> itemsActuales = carritoItemRepository.findByCarritoId(carrito.getId());
        return mapToResponse(carrito, itemsActuales, sucursalId);
    }

    /**
     * Elimina un ítem del carrito.
     */
    @Transactional
    public CarritoResponse eliminarItem(UUID tenantId, String sessionToken, Long itemId, Integer sucursalId) {
        Carrito carrito = carritoRepository.findByTenantIdAndSessionToken(tenantId, sessionToken)
                .orElseThrow(() -> new ResourceNotFoundException("Carrito no encontrado."));

        CarritoItem item = carritoItemRepository.findById(itemId)
                .filter(i -> i.getCarrito().getId().equals(carrito.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ítem no encontrado en su cesta de compra."));

        carritoItemRepository.delete(item);

        List<CarritoItem> itemsActuales = carritoItemRepository.findByCarritoId(carrito.getId());
        return mapToResponse(carrito, itemsActuales, sucursalId);
    }

    /**
     * Vacía completamente los ítems de un carrito.
     */
    @Transactional
    public void vaciarCarrito(UUID carritoId) {
        carritoItemRepository.deleteByCarritoId(carritoId);
    }

    /**
     * Fusión de carrito invitado con carrito de cliente autenticado.
     */
    @Transactional
    public void fusionarCarritoInvitado(UUID tenantId, String sessionToken, Usuario usuario) {
        if (usuario == null || sessionToken == null) return;

        Optional<Carrito> carritoInvitadoOpt = carritoRepository.findByTenantIdAndSessionToken(tenantId, sessionToken);
        if (carritoInvitadoOpt.isEmpty()) return;

        Carrito carritoInvitado = carritoInvitadoOpt.get();
        Optional<Carrito> carritoUsuarioOpt = carritoRepository.findByTenantIdAndUsuarioClienteId(tenantId, usuario.getId());

        if (carritoUsuarioOpt.isPresent() && !carritoUsuarioOpt.get().getId().equals(carritoInvitado.getId())) {
            Carrito carritoUsuario = carritoUsuarioOpt.get();
            List<CarritoItem> itemsInvitado = carritoItemRepository.findByCarritoId(carritoInvitado.getId());
            for (CarritoItem itemInv : itemsInvitado) {
                Optional<CarritoItem> existing = carritoItemRepository.findByCarritoIdAndVarianteProductoId(
                        carritoUsuario.getId(), itemInv.getVarianteProducto().getId());
                if (existing.isPresent()) {
                    existing.get().setCantidad(existing.get().getCantidad() + itemInv.getCantidad());
                    carritoItemRepository.save(existing.get());
                } else {
                    itemInv.setCarrito(carritoUsuario);
                    carritoItemRepository.save(itemInv);
                }
            }
            carritoRepository.delete(carritoInvitado);
        } else {
            carritoInvitado.setUsuarioCliente(usuario);
            carritoRepository.save(carritoInvitado);
        }
    }

    private CarritoResponse mapToResponse(Carrito carrito, List<CarritoItem> items, Integer sucursalId) {
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalItems = 0;
        List<CarritoItemResponse> itemResponses = new ArrayList<>();

        for (CarritoItem item : items) {
            VarianteProducto var = item.getVarianteProducto();
            Producto prod = var.getProducto();
            BigDecimal precio = item.getPrecioUnitario() != null ? item.getPrecioUnitario() : var.getPrecio();
            BigDecimal lineaSubtotal = precio.multiply(BigDecimal.valueOf(item.getCantidad()));
            subtotal = subtotal.add(lineaSubtotal);
            totalItems += item.getCantidad();

            int disponible = 0;
            if (sucursalId != null) {
                disponible = stockSucursalRepository.findBySucursalIdAndVarianteProductoId(sucursalId, var.getId())
                        .map(StockSucursal::getStockDisponible)
                        .orElse(0);
            } else {
                List<StockSucursal> stocks = stockSucursalRepository.findByVarianteProductoIdAndTenantId(var.getId(), carrito.getTenant().getId());
                disponible = stocks.stream().mapToInt(StockSucursal::getStockDisponible).sum();
            }

            itemResponses.add(new CarritoItemResponse(
                    item.getId(),
                    var.getId(),
                    prod != null ? prod.getNombre() : "Producto",
                    var.getNombreVariante(),
                    var.getSku(),
                    precio,
                    item.getCantidad(),
                    lineaSubtotal,
                    disponible
            ));
        }

        return new CarritoResponse(carrito.getId(), carrito.getSessionToken(), itemResponses, subtotal, totalItems);
    }
}
