package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.pedido.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión de ventas y pedidos del tenant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository pedidoDetalleRepository;
    private final SucursalRepository sucursalRepository;
    private final ClienteRepository clienteRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final TenantRepository tenantRepository;

    /**
     * Resuelve el tenantId a partir del usuario en sesión o del parámetro opcional (para SuperAdmin).
     */
    public UUID resolverTenantId(Usuario usuarioAuth, UUID tenantIdOverride) {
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

    /**
     * Lista todos los pedidos del tenant autenticado ordenados por fecha descendente.
     */
    @Transactional(readOnly = true)
    public List<PedidoListResponse> listarPedidos(UUID tenantId) {
        List<Pedido> pedidos = pedidoRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        return pedidos.stream().map(this::toListResponse).toList();
    }

    /**
     * Obtiene el detalle completo de una orden con sus líneas de productos asociadas.
     */
    @Transactional(readOnly = true)
    public PedidoDetailResponse obtenerPedidoPorId(UUID tenantId, UUID id) {
        Pedido pedido = pedidoRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));

        List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdWithRelations(id);

        return toDetailResponse(pedido, detalles);
    }

    /**
     * Registra un nuevo pedido / venta de mostrador de forma transaccional.
     *
     * <p>Valida:
     * <ul>
     *   <li>La sucursal debe existir y tener {@code activo == true}. De lo contrario arroja
     *       {@link BadRequestException} ("No se pueden emitir pedidos en una sucursal inactiva.").</li>
     *   <li>Disponibilidad suficiente en {@code stock_sucursal} para cada variante.</li>
     *   <li>Descuenta el stock físico transaccionalmente.</li>
     * </ul>
     * </p>
     *
     * @param tenantId    UUID del tenant autenticado
     * @param usuarioAuth Usuario autenticado que procesa la venta (vendedor)
     * @param request     Payload con la orden a emitir
     * @return {@link PedidoDetailResponse} con la orden y sus detalles
     */
    @Transactional
    public PedidoDetailResponse crearPedido(UUID tenantId, Usuario usuarioAuth, PedidoCreateRequest request) {
        log.info("Iniciando creación de pedido en tenant {} por usuario {}",
                tenantId, usuarioAuth != null ? usuarioAuth.getEmail() : "N/A");

        // 1. Validar que la sucursal seleccionada exista y tenga activo == true
        if (request.sucursalId() == null) {
            throw new BadRequestException("No se pueden emitir pedidos en una sucursal inactiva.");
        }

        Sucursal sucursal = sucursalRepository.findByIdAndTenantId(request.sucursalId(), tenantId)
                .orElseThrow(() -> new BadRequestException("No se pueden emitir pedidos en una sucursal inactiva."));

        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            throw new BadRequestException("No se pueden emitir pedidos en una sucursal inactiva.");
        }

        // 2. Validar que existan ítems en el pedido
        if (request.items() == null || request.items().isEmpty()) {
            throw new BadRequestException("El pedido debe contener al menos un producto.");
        }

        // 3. Resolver Tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("Tenant no encontrado."));

        // 4. Instanciar Pedido
        Pedido pedido = new Pedido();
        pedido.setTenant(tenant);
        pedido.setSucursal(sucursal);
        pedido.setVendedor(usuarioAuth);
        pedido.setEstado("COMPLETADO");
        pedido.setMetodoPago(request.metodoPago() != null && !request.metodoPago().isBlank()
                ? request.metodoPago().toUpperCase().trim()
                : "EFECTIVO");
        pedido.setCreatedAt(LocalDateTime.now());

        BigDecimal totalAcumulado = BigDecimal.ZERO;

        // 5. Verificar disponibilidad y descontar stock para cada variante
        for (PedidoItemRequest item : request.items()) {
            if (item.cantidad() == null || item.cantidad() <= 0) {
                throw new BadRequestException("La cantidad debe ser mayor a 0.");
            }

            VarianteProducto variante = varianteProductoRepository.findByIdAndTenantId(item.varianteId(), tenantId)
                    .orElseThrow(() -> new BadRequestException("Variante no encontrada o no pertenece al tenant: " + item.varianteId()));

            // Verificar disponibilidad en stock_sucursal
            StockSucursal stock = stockSucursalRepository
                    .findBySucursalIdAndVarianteProductoIdAndTenantId(sucursal.getId(), variante.getId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "Stock no configurado para la variante '" + variante.getNombreVariante() + "' en la sucursal " + sucursal.getNombre()));

            int disponible = stock.getStockDisponible();
            if (disponible < item.cantidad()) {
                throw new BadRequestException(
                        "Stock insuficiente para '" + variante.getNombreVariante() + "'. Disponible: " + disponible + ", Solicitado: " + item.cantidad());
            }

            // Descontar stock físico transaccionalmente
            stock.setStockFisico(Math.max(0, stock.getStockFisico() - item.cantidad()));
            stockSucursalRepository.save(stock);

            // Calcular precios y subtotales
            BigDecimal precioUnitario = item.precioUnitario() != null && item.precioUnitario().compareTo(BigDecimal.ZERO) > 0
                    ? item.precioUnitario()
                    : (variante.getPrecio() != null ? variante.getPrecio() : BigDecimal.ZERO);

            BigDecimal subtotal = precioUnitario.multiply(BigDecimal.valueOf(item.cantidad()));
            totalAcumulado = totalAcumulado.add(subtotal);

            // Registrar detalle
            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setProducto(variante.getProducto());
            detalle.setVariante(variante);
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(precioUnitario);
            detalle.setSubtotal(subtotal);

            pedido.getDetalles().add(detalle);
        }

        // 6. Asociar Cliente (opcional para Venta Rápida / Mostrador)
        if (request.clienteId() != null) {
            Cliente cliente = clienteRepository.findById(request.clienteId())
                    .filter(c -> c.getTenant().getId().equals(tenantId))
                    .orElse(null);
            if (cliente != null) {
                pedido.setCliente(cliente);
                BigDecimal clvPrevio = cliente.getClvAcumulado() != null ? cliente.getClvAcumulado() : BigDecimal.ZERO;
                cliente.setClvAcumulado(clvPrevio.add(totalAcumulado));
                clienteRepository.save(cliente);
            }
        }

        // 7. Generar Número de Pedido único (ej. PED-2026-009)
        int anio = LocalDate.now().getYear();
        long correlativo = pedidoRepository.countByTenantId(tenantId) + 1;
        String numeroPedido = String.format("PED-%d-%03d", anio, correlativo);
        while (pedidoRepository.existsByTenantIdAndNumeroPedido(tenantId, numeroPedido)) {
            correlativo++;
            numeroPedido = String.format("PED-%d-%03d", anio, correlativo);
        }

        pedido.setNumeroPedido(numeroPedido);
        pedido.setTotal(totalAcumulado);

        // 8. Persistir Pedido y sus detalles en cascada
        Pedido pedidoGuardado = pedidoRepository.save(pedido);

        log.info("Pedido {} creado con éxito en sucursal {} con total {}",
                pedidoGuardado.getNumeroPedido(), sucursal.getNombre(), pedidoGuardado.getTotal());

        return obtenerPedidoPorId(tenantId, pedidoGuardado.getId());
    }

    /**
     * Cancela una orden y revierte de forma transaccional el inventario físico
     * y el Customer Lifetime Value (CLV) del cliente si aplica.
     *
     * @param tenantId UUID del tenant autenticado
     * @param pedidoId UUID del pedido a anular
     * @return {@link PedidoDetailResponse} actualizado con estado CANCELADO
     */
    @Transactional
    public PedidoDetailResponse cancelarPedido(UUID tenantId, UUID pedidoId) {
        log.info("Solicitando cancelación de pedido {} en tenant {}", pedidoId, tenantId);

        Pedido pedido = pedidoRepository.findByIdAndTenantId(pedidoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));

        if ("CANCELADO".equalsIgnoreCase(pedido.getEstado())) {
            throw new BadRequestException("El pedido ya se encuentra cancelado.");
        }

        pedido.setEstado("CANCELADO");

        // REVERSIÓN DE INVENTARIO:
        // Para cada PedidoDetalle del pedido:
        // Buscar la entidad StockSucursal correspondiente a (sucursal_id, variante_producto_id) bajo ese tenantId.
        // Incrementar el stock físico: stock.setStockFisico(stock.getStockFisico() + detalle.getCantidad()).
        // Persistir en stockSucursalRepository.save(stock).
        List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdWithRelations(pedidoId);
        if (pedido.getSucursal() != null) {
            Integer sucursalId = pedido.getSucursal().getId();
            for (PedidoDetalle detalle : detalles) {
                if (detalle.getVariante() != null && detalle.getCantidad() != null && detalle.getCantidad() > 0) {
                    stockSucursalRepository.findBySucursalIdAndVarianteProductoIdAndTenantId(
                            sucursalId, detalle.getVariante().getId(), tenantId
                    ).ifPresent(stock -> {
                        stock.setStockFisico(stock.getStockFisico() + detalle.getCantidad());
                        stockSucursalRepository.save(stock);
                        log.info("Revertido stock físico de variante {} en sucursal {}: nuevo stock={}",
                                detalle.getVariante().getId(), sucursalId, stock.getStockFisico());
                    });
                }
            }
        }

        // REVERSIÓN DE CLV:
        // Si el pedido tenía un cliente asignado, descontar el monto del total facturado acumulado:
        // cliente.setClvAcumulado(cliente.getClvAcumulado().subtract(pedido.getTotal())).
        if (pedido.getCliente() != null && pedido.getTotal() != null) {
            Cliente cliente = pedido.getCliente();
            BigDecimal clvActual = cliente.getClvAcumulado() != null ? cliente.getClvAcumulado() : BigDecimal.ZERO;
            BigDecimal nuevoClv = clvActual.subtract(pedido.getTotal());
            if (nuevoClv.compareTo(BigDecimal.ZERO) < 0) {
                nuevoClv = BigDecimal.ZERO;
            }
            cliente.setClvAcumulado(nuevoClv);
            clienteRepository.save(cliente);
            log.info("Revertido CLV de cliente {}: nuevo CLV={}", cliente.getId(), nuevoClv);
        }

        Pedido guardado = pedidoRepository.save(pedido);
        log.info("Pedido {} cancelado exitosamente", guardado.getNumeroPedido());

        return toDetailResponse(guardado, detalles);
    }

    /**
     * Cuenta el total de pedidos pendientes (PENDIENTE y PENDIENTE_PAGO) para el dashboard de KPIs.
     */
    @Transactional(readOnly = true)
    public long contarPedidosPendientes(UUID tenantId) {
        return pedidoRepository.countPendientesByTenantId(tenantId);
    }

    private String resolverNombreCliente(Pedido p) {
        if (p.getNombreComprador() != null && !p.getNombreComprador().isBlank()) {
            return p.getNombreComprador().trim();
        }
        if (p.getCliente() != null && p.getCliente().getRazonSocialONombre() != null
                && !p.getCliente().getRazonSocialONombre().isBlank()
                && !"Cliente General".equalsIgnoreCase(p.getCliente().getRazonSocialONombre().trim())) {
            return p.getCliente().getRazonSocialONombre().trim();
        }
        return "Cliente General";
    }

    private String resolverEmailCliente(Pedido p) {
        if (p.getEmailComprador() != null && !p.getEmailComprador().isBlank()) {
            return p.getEmailComprador().trim();
        }
        return p.getCliente() != null ? p.getCliente().getEmail() : null;
    }

    private String resolverTelefonoCliente(Pedido p) {
        if (p.getTelefonoComprador() != null && !p.getTelefonoComprador().isBlank()) {
            return p.getTelefonoComprador().trim();
        }
        return p.getCliente() != null ? p.getCliente().getTelefono() : null;
    }

    private String resolverCiNitCliente(Pedido p) {
        if (p.getCiNitComprador() != null && !p.getCiNitComprador().isBlank()) {
            return p.getCiNitComprador().trim();
        }
        return p.getCliente() != null ? p.getCliente().getCiNit() : null;
    }

    private PedidoListResponse toListResponse(Pedido p) {
        return new PedidoListResponse(
                p.getId(),
                p.getNumeroPedido(),
                p.getCliente() != null ? p.getCliente().getId() : null,
                resolverNombreCliente(p),
                resolverEmailCliente(p),
                p.getSucursal() != null ? p.getSucursal().getId() : null,
                p.getSucursal() != null ? p.getSucursal().getNombre() : "Casa Matriz",
                p.getVendedor() != null ? p.getVendedor().getId() : null,
                p.getVendedor() != null ? p.getVendedor().getNombreCompleto() : "Online / Sistema",
                p.getMetodoPago() != null ? p.getMetodoPago() : "EFECTIVO",
                p.getTotal(),
                p.getEstado(),
                p.getCreatedAt(),
                p.getNombreComprador(),
                p.getEmailComprador(),
                p.getTelefonoComprador(),
                p.getCiNitComprador()
        );
    }

    private PedidoDetailResponse toDetailResponse(Pedido pedido, List<PedidoDetalle> detalles) {
        List<PedidoDetalleItemResponse> itemResponses = detalles.stream().map(d -> new PedidoDetalleItemResponse(
                d.getId(),
                d.getProducto() != null ? d.getProducto().getId() : null,
                d.getProducto() != null ? d.getProducto().getNombre() : "Producto Eliminado",
                d.getVariante() != null ? d.getVariante().getId() : null,
                d.getVariante() != null ? d.getVariante().getNombreVariante() : null,
                d.getVariante() != null ? d.getVariante().getSku() : null,
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getSubtotal()
        )).toList();

        return new PedidoDetailResponse(
                pedido.getId(),
                pedido.getNumeroPedido(),
                pedido.getCliente() != null ? pedido.getCliente().getId() : null,
                resolverNombreCliente(pedido),
                resolverEmailCliente(pedido),
                resolverCiNitCliente(pedido),
                resolverTelefonoCliente(pedido),
                pedido.getSucursal() != null ? pedido.getSucursal().getId() : null,
                pedido.getSucursal() != null ? pedido.getSucursal().getNombre() : "Casa Matriz",
                pedido.getVendedor() != null ? pedido.getVendedor().getId() : null,
                pedido.getVendedor() != null ? pedido.getVendedor().getNombreCompleto() : "Online / Sistema",
                pedido.getMetodoPago() != null ? pedido.getMetodoPago() : "EFECTIVO",
                pedido.getTotal(),
                pedido.getEstado(),
                pedido.getCreatedAt(),
                itemResponses,
                pedido.getNombreComprador(),
                pedido.getEmailComprador(),
                pedido.getTelefonoComprador(),
                pedido.getCiNitComprador()
        );
    }
}
