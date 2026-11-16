package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.pedido.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import com.saas.crm.security.audit.Auditable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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
@Slf4j
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository pedidoDetalleRepository;
    private final SucursalRepository sucursalRepository;
    private final ClienteRepository clienteRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final TenantRepository tenantRepository;
    private final PagoRepository pagoRepository;
    private final KardexService kardexService;
    private final EnvioRepository envioRepository;
    private final PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository;

    @Autowired
    public PedidoService(
            PedidoRepository pedidoRepository,
            PedidoDetalleRepository pedidoDetalleRepository,
            SucursalRepository sucursalRepository,
            ClienteRepository clienteRepository,
            VarianteProductoRepository varianteProductoRepository,
            StockSucursalRepository stockSucursalRepository,
            TenantRepository tenantRepository,
            PagoRepository pagoRepository,
            KardexService kardexService,
            EnvioRepository envioRepository,
            PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.pedidoDetalleRepository = pedidoDetalleRepository;
        this.sucursalRepository = sucursalRepository;
        this.clienteRepository = clienteRepository;
        this.varianteProductoRepository = varianteProductoRepository;
        this.stockSucursalRepository = stockSucursalRepository;
        this.tenantRepository = tenantRepository;
        this.pagoRepository = pagoRepository;
        this.kardexService = kardexService;
        this.envioRepository = envioRepository;
        this.pedidoHistorialEstadoRepository = pedidoHistorialEstadoRepository;
    }

    public PedidoService(
            PedidoRepository pedidoRepository,
            PedidoDetalleRepository pedidoDetalleRepository,
            SucursalRepository sucursalRepository,
            ClienteRepository clienteRepository,
            VarianteProductoRepository varianteProductoRepository,
            StockSucursalRepository stockSucursalRepository,
            TenantRepository tenantRepository,
            PagoRepository pagoRepository,
            KardexService kardexService,
            EnvioRepository envioRepository) {
        this(pedidoRepository, pedidoDetalleRepository, sucursalRepository,
                clienteRepository, varianteProductoRepository, stockSucursalRepository,
                tenantRepository, pagoRepository, kardexService, envioRepository, null);
    }

    public PedidoService(
            PedidoRepository pedidoRepository,
            PedidoDetalleRepository pedidoDetalleRepository,
            SucursalRepository sucursalRepository,
            ClienteRepository clienteRepository,
            VarianteProductoRepository varianteProductoRepository,
            StockSucursalRepository stockSucursalRepository,
            TenantRepository tenantRepository,
            PagoRepository pagoRepository,
            KardexService kardexService) {
        this(pedidoRepository, pedidoDetalleRepository, sucursalRepository,
                clienteRepository, varianteProductoRepository, stockSucursalRepository,
                tenantRepository, pagoRepository, kardexService, null, null);
    }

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
        java.util.Map<UUID, String> estadosEnvio = java.util.Collections.emptyMap();
        if (envioRepository != null) {
            estadosEnvio = envioRepository.findByTenantId(tenantId).stream()
                    .filter(e -> e.getPedido() != null && e.getPedido().getId() != null)
                    .collect(java.util.stream.Collectors.toMap(
                            e -> e.getPedido().getId(),
                            Envio::getEstadoEnvio,
                            (a, b) -> a
                    ));
        }
        final java.util.Map<UUID, String> finalEstados = estadosEnvio;
        return pedidos.stream().map(p -> toListResponse(p, finalEstados.get(p.getId()))).toList();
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
    @Auditable(modulo = "PEDIDOS", accion = "VENTA_MOSTRADOR", descripcion = "Registro de venta en mostrador")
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
        List<MovimientoVentaPendiente> movimientosPendientes = new java.util.ArrayList<>();

        // 5. Verificar disponibilidad y descontar stock para cada variante
        for (PedidoItemRequest item : request.items()) {
            if (item.cantidad() == null || item.cantidad() <= 0) {
                throw new BadRequestException("La cantidad debe ser mayor a 0.");
            }

            VarianteProducto variante = varianteProductoRepository.findByIdAndTenantId(item.varianteId(), tenantId)
                    .orElseThrow(() -> new BadRequestException("Variante no encontrada o no pertenece al tenant: " + item.varianteId()));

            if (!Boolean.TRUE.equals(variante.getActivo())) {
                throw new BadRequestException("La variante '" + variante.getNombreVariante() + "' no se encuentra activa.");
            }
            if (variante.getProducto() != null) {
                if (!Boolean.TRUE.equals(variante.getProducto().getActivo())) {
                    throw new BadRequestException("El producto '" + variante.getProducto().getNombre() + "' no se encuentra activo.");
                }
                if (variante.getProducto().getCategoria() != null && !Boolean.TRUE.equals(variante.getProducto().getCategoria().getActivo())) {
                    throw new BadRequestException("La categoría '" + variante.getProducto().getCategoria().getNombre() + "' se encuentra inactiva.");
                }
            }

            // Verificar disponibilidad en stock_sucursal con bloqueo pesimista
            StockSucursal stock = stockSucursalRepository
                    .findBySucursalAndVarianteForUpdate(sucursal.getId(), variante.getId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "Stock no configurado para la variante '" + variante.getNombreVariante() + "' en la sucursal " + sucursal.getNombre()));

            int disponible = stock.getStockDisponible();
            if (disponible < item.cantidad()) {
                throw new BadRequestException(
                        "Stock insuficiente para '" + variante.getNombreVariante() + "'. Disponible: " + disponible + ", Solicitado: " + item.cantidad());
            }

            // Descontar stock físico transaccionalmente
            int stockAnterior = stock.getStockFisico();
            int stockNuevo = Math.max(0, stockAnterior - item.cantidad());
            stock.setStockFisico(stockNuevo);
            stockSucursalRepository.save(stock);
            movimientosPendientes.add(new MovimientoVentaPendiente(variante, item.cantidad(), stockAnterior, stockNuevo));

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
            detalle.setCostoUnitarioSnapshot(variante.getCosto() != null ? variante.getCosto() : BigDecimal.ZERO);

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

        // 9. Registrar trazabilidad histórica en Kardex para cada línea de venta
        for (MovimientoVentaPendiente mp : movimientosPendientes) {
            kardexService.registrarMovimiento(
                    tenant,
                    sucursal,
                    mp.variante(),
                    usuarioAuth,
                    "VENTA",
                    mp.cantidad(),
                    mp.stockAnterior(),
                    mp.stockNuevo(),
                    pedidoGuardado.getNumeroPedido(),
                    "Venta en mostrador - Pedido " + pedidoGuardado.getNumeroPedido()
            );
        }

        // 10. Consistencia de Pago en Mostrador (Venta Presencial nace en COMPLETADO)
        Pago pago = new Pago();
        pago.setTenant(tenant);
        pago.setPedido(pedidoGuardado);
        pago.setMetodoPago(pedidoGuardado.getMetodoPago());
        pago.setMonto(pedidoGuardado.getTotal());
        pago.setEstado("APROBADO");
        pago.setTransaccionId("POS-" + pedidoGuardado.getNumeroPedido());
        pago.setCreatedAt(pedidoGuardado.getCreatedAt());
        pagoRepository.save(pago);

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
    @Auditable(modulo = "PEDIDOS", accion = "ANULAR_PEDIDO", descripcion = "Anulación de pedido")
    @Transactional
    public PedidoDetailResponse cancelarPedido(UUID tenantId, UUID pedidoId) {
        log.info("Solicitando cancelación de pedido {} en tenant {}", pedidoId, tenantId);

        Pedido pedido = pedidoRepository.findByIdAndTenantId(pedidoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));

        String estadoPrevio = pedido.getEstado();
        if ("CANCELADO".equalsIgnoreCase(estadoPrevio) || "CANCELADO_EXPIRADO".equalsIgnoreCase(estadoPrevio)) {
            throw new BadRequestException("El pedido ya se encuentra cancelado o expirado.");
        }

        pedido.setEstado("CANCELADO");

        List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdWithRelations(pedidoId);
        Integer sucursalId = pedido.getSucursal() != null ? pedido.getSucursal().getId() : null;

        if ("COMPLETADO".equalsIgnoreCase(estadoPrevio)) {
            // Reversión de stock físico con bloqueo pesimista
            if (sucursalId != null) {
                for (PedidoDetalle detalle : detalles) {
                    if (detalle.getVariante() != null && detalle.getCantidad() != null && detalle.getCantidad() > 0) {
                        stockSucursalRepository.findBySucursalAndVarianteForUpdate(
                                sucursalId, detalle.getVariante().getId(), tenantId
                        ).ifPresent(stock -> {
                            int stockAnterior = stock.getStockFisico();
                            int stockNuevo = stockAnterior + detalle.getCantidad();
                            stock.setStockFisico(stockNuevo);
                            stockSucursalRepository.save(stock);
                            log.info("Revertido stock físico de variante {} en sucursal {}: nuevo stock={}",
                                    detalle.getVariante().getId(), sucursalId, stock.getStockFisico());

                            kardexService.registrarMovimiento(
                                    pedido.getTenant(),
                                    stock.getSucursal(),
                                    detalle.getVariante(),
                                    pedido.getVendedor(),
                                    "ANULACION_VENTA",
                                    detalle.getCantidad(),
                                    stockAnterior,
                                    stockNuevo,
                                    pedido.getNumeroPedido(),
                                    "Anulación de pedido " + pedido.getNumeroPedido()
                            );
                        });
                    }
                }
            }

            // Reversión de CLV de cliente si aplica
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

            // Cambiar estado de pagos asociados a ANULADO / RECHAZADO
            List<Pago> pagos = pagoRepository.findByPedidoId(pedido.getId());
            for (Pago pago : pagos) {
                if ("APROBADO".equalsIgnoreCase(pago.getEstado())) {
                    pago.setEstado("ANULADO");
                } else {
                    pago.setEstado("RECHAZADO");
                }
                pagoRepository.save(pago);
            }
        } else if ("PENDIENTE".equalsIgnoreCase(estadoPrevio) || "PENDIENTE_PAGO".equalsIgnoreCase(estadoPrevio)) {
            // Liberar stock reservado con bloqueo pesimista
            if (sucursalId != null) {
                for (PedidoDetalle detalle : detalles) {
                    if (detalle.getVariante() != null && detalle.getCantidad() != null && detalle.getCantidad() > 0) {
                        stockSucursalRepository.findBySucursalAndVarianteForUpdate(
                                sucursalId, detalle.getVariante().getId(), tenantId
                        ).ifPresent(stock -> {
                            stock.liberar(detalle.getCantidad());
                            stockSucursalRepository.save(stock);
                            log.info("Liberado stock reservado de variante {} en sucursal {}: nuevo reservado={}",
                                    detalle.getVariante().getId(), sucursalId, stock.getStockReservado());
                        });
                    }
                }
            }

            // Marcar pagos pendientes como RECHAZADO
            List<Pago> pagos = pagoRepository.findByPedidoId(pedido.getId());
            for (Pago pago : pagos) {
                if ("PENDIENTE".equalsIgnoreCase(pago.getEstado())) {
                    pago.setEstado("RECHAZADO");
                    pagoRepository.save(pago);
                }
            }
        }

        Pedido guardado = pedidoRepository.save(pedido);
        log.info("Pedido {} cancelado exitosamente", guardado.getNumeroPedido());

        if (pedidoHistorialEstadoRepository != null) {
            pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                    guardado.getTenant(),
                    guardado,
                    "CANCELADO",
                    "Pedido cancelado en el sistema"
            ));
        }

        if (envioRepository != null) {
            envioRepository.findByTenantIdAndPedidoId(tenantId, pedido.getId()).ifPresent(envio -> {
                envio.setEstadoEnvio("CANCELADO");
                envio.setUpdatedAt(LocalDateTime.now());
                envioRepository.save(envio);
            });
        }

        return toDetailResponse(guardado, detalles);
    }

    /**
     * Actualiza el estado y datos de despacho logístico de un pedido existente.
     *
     * <p>PATCH {@code /api/v1/admin/pedidos/{pedidoId}/envio}</p>
     */
    @Auditable(modulo = "PEDIDOS", accion = "ACTUALIZAR_ENVIO", descripcion = "Actualización de despacho logístico de pedido")
    @Transactional
    public PedidoDetailResponse actualizarEnvio(UUID tenantId, UUID pedidoId, EnvioUpdateRequest request) {
        log.info("Actualizando despacho logístico para pedido {} en tenant {}", pedidoId, tenantId);

        Pedido pedido = pedidoRepository.findByIdAndTenantId(pedidoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));

        String estadoPedido = pedido.getEstado();
        if ("CANCELADO".equalsIgnoreCase(estadoPedido) || "CANCELADO_EXPIRADO".equalsIgnoreCase(estadoPedido)) {
            throw new BadRequestException("No se puede gestionar el despacho de un pedido cancelado.");
        }

        Envio envio = envioRepository.findByTenantIdAndPedidoId(tenantId, pedidoId)
                .orElseGet(() -> {
                    Envio nuevo = new Envio();
                    nuevo.setTenant(pedido.getTenant());
                    nuevo.setPedido(pedido);
                    nuevo.setModalidad("DELIVERY_DOMICILIO");
                    nuevo.setCostoEnvio(BigDecimal.ZERO);
                    nuevo.setEstadoEnvio("PREPARACION");
                    nuevo.setCreatedAt(LocalDateTime.now());
                    return nuevo;
                });

        if (request != null) {
            if (request.estadoEnvio() != null && !request.estadoEnvio().isBlank()) {
                String nuevoEstado = request.estadoEnvio().trim().toUpperCase();
                envio.setEstadoEnvio(nuevoEstado);

                if ("EN_CAMINO".equals(nuevoEstado)) {
                    if (envio.getFechaDespacho() == null) {
                        envio.setFechaDespacho(LocalDateTime.now());
                    }
                } else if ("ENTREGADO".equals(nuevoEstado)) {
                    if (envio.getFechaEntregaReal() == null) {
                        envio.setFechaEntregaReal(LocalDateTime.now());
                    }
                    if (envio.getFechaDespacho() == null) {
                        envio.setFechaDespacho(LocalDateTime.now());
                    }
                }
            }

            if (request.numeroGuia() != null) {
                envio.setGuiaTracking(request.numeroGuia().trim());
            }

            if (request.transportista() != null) {
                envio.setTransportista(request.transportista().trim());
            }

            if (request.notasLogistica() != null) {
                envio.setNotasLogistica(request.notasLogistica().trim());
            }
        }

        envio.setUpdatedAt(LocalDateTime.now());
        envioRepository.save(envio);

        if (pedidoHistorialEstadoRepository != null && request != null && request.estadoEnvio() != null) {
            String est = request.estadoEnvio().trim().toUpperCase();
            if ("ENTREGADO".equals(est)) {
                pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                        pedido.getTenant(),
                        pedido,
                        "ENTREGADO",
                        "El pedido ha sido entregado exitosamente."
                ));
            } else if ("PREPARACION".equals(est) || "EN_CAMINO".equals(est)) {
                pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                        pedido.getTenant(),
                        pedido,
                        "EN_PREPARACION",
                        "EN_CAMINO".equals(est)
                                ? "El pedido está en camino a su destino."
                                : "El pedido está en proceso de preparación."
                ));
            }
        }

        List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdWithRelations(pedidoId);
        return toDetailResponse(pedido, detalles);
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
        return toListResponse(p, null);
    }

    private PedidoListResponse toListResponse(Pedido p, String estadoEnvio) {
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
                p.getCiNitComprador(),
                estadoEnvio,
                p.getUtilidad()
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

        Envio envio = null;
        if (envioRepository != null && pedido.getTenant() != null && pedido.getId() != null) {
            envio = envioRepository.findByTenantIdAndPedidoId(pedido.getTenant().getId(), pedido.getId()).orElse(null);
        }

        BigDecimal utilidadDetalles = BigDecimal.ZERO;
        for (PedidoDetalle d : detalles) {
            BigDecimal costoUnit = d.getCostoUnitarioSnapshot() != null ? d.getCostoUnitarioSnapshot() : BigDecimal.ZERO;
            BigDecimal costoTotal = costoUnit.multiply(BigDecimal.valueOf(d.getCantidad()));
            BigDecimal subtotal = d.getSubtotal() != null ? d.getSubtotal() : BigDecimal.ZERO;
            utilidadDetalles = utilidadDetalles.add(subtotal.subtract(costoTotal));
        }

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
                pedido.getCiNitComprador(),
                envio != null ? envio.getId() : null,
                envio != null ? envio.getEstadoEnvio() : "PENDIENTE",
                envio != null ? envio.getGuiaTracking() : null,
                envio != null ? envio.getTransportista() : null,
                envio != null ? envio.getDireccionDestino() : null,
                envio != null ? envio.getModalidad() : "RETIRO_SUCURSAL",
                envio != null && envio.getUpdatedAt() != null ? envio.getUpdatedAt() : (envio != null ? envio.getCreatedAt() : pedido.getCreatedAt()),
                pedido.getUtilidad() != null && pedido.getUtilidad().compareTo(BigDecimal.ZERO) != 0 ? pedido.getUtilidad() : utilidadDetalles
        );
    }

    private record MovimientoVentaPendiente(
            VarianteProducto variante,
            int cantidad,
            int stockAnterior,
            int stockNuevo
    ) {}
}
