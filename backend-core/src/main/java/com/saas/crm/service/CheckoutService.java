package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.ecommerce.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CheckoutService {

    private final CarritoRepository carritoRepository;
    private final CarritoItemRepository carritoItemRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final SucursalRepository sucursalRepository;
    private final PedidoRepository pedidoRepository;
    private final PagoRepository pagoRepository;
    private final EnvioRepository envioRepository;
    private final ClienteRepository clienteRepository;
    private final TenantRepository tenantRepository;
    private final CarritoService carritoService;
    private final KardexService kardexService;
    private final PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository;

    /**
     * Procesa la reserva de inventario atómica y crea la orden en estado
     * PENDIENTE_PAGO.
     */
    @Auditable(modulo = "PEDIDOS", accion = "CHECKOUT_ECOMMERCE", descripcion = "Checkout ecommerce en línea")
    @Transactional
    public CheckoutResponse procesarCheckout(UUID tenantId, String sessionToken, Usuario usuarioAuth,
            CheckoutRequest request) {
        log.info("Iniciando checkout transaccional para tenant {} y session {}", tenantId, sessionToken);

        // 1. Resolver modalidad y obtener carrito
        String modalidad = (request.modalidadEnvio() != null && !request.modalidadEnvio().isBlank())
                ? request.modalidadEnvio().toUpperCase().trim()
                : "RETIRO_SUCURSAL";

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado."));

        String effectiveSessionToken = (request.sessionToken() != null && !request.sessionToken().isBlank())
                ? request.sessionToken()
                : sessionToken;

        Carrito carrito = carritoRepository.findByTenantIdAndSessionToken(tenantId, effectiveSessionToken)
                .orElseThrow(() -> new BadRequestException("No se encontró una cesta de compras activa."));

        List<CarritoItem> items = carritoItemRepository.findByCarritoId(carrito.getId())
                .stream()
                .sorted(Comparator.comparing(i -> i.getVarianteProducto().getId()))
                .toList();

        if (items.isEmpty()) {
            throw new BadRequestException("La cesta de compra está vacía.");
        }

        // 2. Determinar la sucursal de origen / inventario según la modalidad
        Sucursal sucursal = null;
        if ("DELIVERY_DOMICILIO".equals(modalidad)) {
            // Si el cliente seleccionó una sucursal, verificar si tiene stock suficiente para todos los ítems
            if (request.sucursalId() != null) {
                Sucursal sucCandidata = sucursalRepository.findByIdAndTenantId(request.sucursalId(), tenantId).orElse(null);
                if (sucCandidata != null && Boolean.TRUE.equals(sucCandidata.getActivo()) && tieneStockSuficiente(sucCandidata.getId(), items, tenantId)) {
                    sucursal = sucCandidata;
                }
            }

            // Si no se especificó o no tiene stock, buscar cualquier sucursal activa del tenant que tenga stock para todo el pedido
            if (sucursal == null) {
                List<Sucursal> sucursalesActivas = sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId).stream()
                        .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                        .toList();

                for (Sucursal s : sucursalesActivas) {
                    if (tieneStockSuficiente(s.getId(), items, tenantId)) {
                        sucursal = s;
                        break;
                    }
                }
            }

            // Si ninguna sucursal puede satisfacer la entrega a domicilio completa
            if (sucursal == null) {
                for (CarritoItem item : items) {
                    VarianteProducto var = item.getVarianteProducto();
                    int maxStockDisponibleEnTenant = stockSucursalRepository.findByVarianteProductoIdAndTenantId(var.getId(), tenantId).stream()
                            .mapToInt(StockSucursal::getStockDisponible)
                            .max().orElse(0);
                    if (maxStockDisponibleEnTenant < item.getCantidad()) {
                        throw new BadRequestException("Stock insuficiente para '" + var.getNombreVariante()
                                + "'. Existencias disponibles para despacho a domicilio: " + maxStockDisponibleEnTenant
                                + ", Solicitado: " + item.getCantidad() + ".");
                    }
                }

                List<Sucursal> sucursalesActivas = sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId).stream()
                        .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                        .toList();
                if (sucursalesActivas.isEmpty()) {
                    throw new BadRequestException("No existen sucursales activas registradas para despachar el pedido.");
                }
                sucursal = sucursalesActivas.get(0);
            }
        } else {
            // RETIRO_SUCURSAL: El cliente exige retirar en la sucursal indicada
            if (request.sucursalId() == null) {
                throw new BadRequestException("Debes seleccionar una sucursal para el retiro de tu compra.");
            }

            sucursal = sucursalRepository.findByIdAndTenantId(request.sucursalId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "La sucursal seleccionada no existe o no pertenece a este comercio."));

            if (!Boolean.TRUE.equals(sucursal.getActivo())) {
                throw new BadRequestException("La sucursal seleccionada se encuentra inactiva.");
            }

            // Validar stock disponible específicamente para la sucursal de retiro
            for (CarritoItem item : items) {
                VarianteProducto var = item.getVarianteProducto();
                StockSucursal stock = stockSucursalRepository
                        .findBySucursalIdAndVarianteProductoId(sucursal.getId(), var.getId())
                        .orElse(null);
                int disponible = stock != null ? stock.getStockDisponible() : 0;

                if (disponible < item.getCantidad()) {
                    final Integer sucursalRetiroId = sucursal.getId();
                    List<String> otrasConStock = sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId).stream()
                            .filter(s -> Boolean.TRUE.equals(s.getActivo()) && !s.getId().equals(sucursalRetiroId))
                            .filter(s -> stockSucursalRepository.findBySucursalIdAndVarianteProductoId(s.getId(), var.getId())
                                    .map(ss -> ss.getStockDisponible() >= item.getCantidad()).orElse(false))
                            .map(Sucursal::getNombre)
                            .toList();

                    String msg = "Stock insuficiente para '" + var.getNombreVariante() + "' en la sucursal "
                            + sucursal.getNombre() + ". Disponible: " + disponible + ", Solicitado: " + item.getCantidad();
                    if (!otrasConStock.isEmpty()) {
                        msg += ". (Disponible para retiro en: " + String.join(", ", otrasConStock) + ")";
                    }
                    throw new BadRequestException(msg);
                }
            }
        }

        // 3. Reserva Atómica en StockSucursal (incrementar stock_reservado con bloqueo pesimista ordenado)
        final Sucursal sucursalFulfillment = sucursal;
        for (CarritoItem item : items) {
            VarianteProducto var = item.getVarianteProducto();
            StockSucursal stock = stockSucursalRepository
                    .findBySucursalAndVarianteForUpdate(sucursalFulfillment.getId(), var.getId(), tenantId)
                    .orElseGet(() -> {
                        StockSucursal nuevo = new StockSucursal();
                        nuevo.setTenant(tenant);
                        nuevo.setSucursal(sucursalFulfillment);
                        nuevo.setVarianteProducto(var);
                        nuevo.setStockFisico(0);
                        nuevo.setStockReservado(0);
                        nuevo.setStockMinimo(5);
                        return stockSucursalRepository.save(nuevo);
                    });

            if (stock.getStockDisponible() < item.getCantidad()) {
                throw new BadRequestException("Stock insuficiente para '" + var.getNombreVariante() + "' en "
                        + sucursalFulfillment.getNombre() + ". Disponible: " + stock.getStockDisponible()
                        + ", Solicitado: " + item.getCantidad());
            }

            stock.reservar(item.getCantidad());
            stockSucursalRepository.save(stock);
        }

        // 5. Crear o vincular Cliente
        String emailClean = (request.emailCliente() != null && !request.emailCliente().isBlank())
                ? request.emailCliente().trim().toLowerCase()
                : null;
        String ciNitClean = (request.ciNitCliente() != null && !request.ciNitCliente().isBlank())
                ? request.ciNitCliente().trim()
                : null;
        String nombreClean = (request.nombreCliente() != null && !request.nombreCliente().isBlank())
                ? request.nombreCliente().trim()
                : "Comprador Web";
        String telefonoClean = (request.telefonoCliente() != null && !request.telefonoCliente().isBlank())
                ? request.telefonoCliente().trim()
                : null;

        Cliente cliente = null;
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Cliente cli) {
            cliente = cli;
        }

        if (cliente == null) {
            UUID clienteLogueadoId = "ROLE_CLIENTE".equals(com.saas.crm.security.TenantContext.getUserRole())
                    ? com.saas.crm.security.TenantContext.getUserId()
                    : null;
            if (clienteLogueadoId != null) {
                cliente = clienteRepository.findByIdAndTenantId(clienteLogueadoId, tenantId).orElse(null);
            }
        }

        if (cliente == null && emailClean != null) {
            cliente = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantId, emailClean).orElse(null);
        }
        if (cliente == null && ciNitClean != null) {
            cliente = clienteRepository.findByTenantIdAndCiNit(tenantId, ciNitClean).orElse(null);
        }

        if (cliente == null && (emailClean != null || ciNitClean != null || !nombreClean.isBlank())) {
            Cliente nuevo = new Cliente();
            nuevo.setTenant(tenant);
            nuevo.setEmail(emailClean);
            nuevo.setRazonSocialONombre(nombreClean);
            nuevo.setTelefono(telefonoClean);
            nuevo.setCiNit(ciNitClean);
            if (request.direccionDestino() != null && !request.direccionDestino().isBlank()) {
                nuevo.setDireccion(request.direccionDestino().trim());
            }
            nuevo.setClvAcumulado(BigDecimal.ZERO);
            nuevo.setActivo(true);
            cliente = clienteRepository.save(nuevo);
        } else if (cliente != null) {
            boolean modificado = false;
            if (nombreClean != null && !nombreClean.isBlank() && !"Comprador Web".equalsIgnoreCase(nombreClean)
                    && (cliente.getRazonSocialONombre() == null || cliente.getRazonSocialONombre().isBlank() || "Comprador Web".equalsIgnoreCase(cliente.getRazonSocialONombre()))) {
                cliente.setRazonSocialONombre(nombreClean);
                modificado = true;
            }
            if (emailClean != null && !emailClean.isBlank() && (cliente.getEmail() == null || cliente.getEmail().isBlank())) {
                cliente.setEmail(emailClean);
                modificado = true;
            }
            if (telefonoClean != null && !telefonoClean.isBlank() && (cliente.getTelefono() == null || cliente.getTelefono().isBlank())) {
                cliente.setTelefono(telefonoClean);
                modificado = true;
            }
            if (ciNitClean != null && !ciNitClean.isBlank() && (cliente.getCiNit() == null || cliente.getCiNit().isBlank())) {
                cliente.setCiNit(ciNitClean);
                modificado = true;
            }
            if (request.direccionDestino() != null && !request.direccionDestino().isBlank()
                    && (cliente.getDireccion() == null || cliente.getDireccion().isBlank())) {
                cliente.setDireccion(request.direccionDestino().trim());
                modificado = true;
            }
            if (modificado) {
                clienteRepository.save(cliente);
            }
        }

        // 6. Generar número de pedido único
        int anio = LocalDate.now().getYear();
        long correlativo = pedidoRepository.countByTenantId(tenantId) + 1;
        String numeroPedido = String.format("WEB-%d-%04d", anio, correlativo);
        while (pedidoRepository.existsByTenantIdAndNumeroPedido(tenantId, numeroPedido)) {
            correlativo++;
            numeroPedido = String.format("WEB-%d-%04d", anio, correlativo);
        }

        // 7. Costo de envío según modalidad
        BigDecimal costoEnvio = BigDecimal.ZERO;
        if ("DELIVERY_DOMICILIO".equals(modalidad)) {
            costoEnvio = new BigDecimal("15.00");
        }

        // 8. Crear Pedido en estado PENDIENTE_PAGO con reserva de 15 minutos
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime expiracion = ahora.plusMinutes(15);

        Pedido pedido = new Pedido();
        pedido.setTenant(tenant);
        pedido.setSucursal(sucursalFulfillment);
        pedido.setSucursalOrigen(sucursalFulfillment);
        pedido.setCliente(cliente);
        pedido.setNombreComprador(nombreClean);
        pedido.setEmailComprador(emailClean);
        pedido.setTelefonoComprador(telefonoClean);
        pedido.setCiNitComprador(ciNitClean);
        pedido.setNumeroPedido(numeroPedido);
        pedido.setCanalOrigen("WEB");
        pedido.setSessionToken(effectiveSessionToken);
        pedido.setEstado("PENDIENTE_PAGO");
        pedido.setMetodoPago(request.metodoPago() != null ? request.metodoPago().toUpperCase().trim() : "QR");
        pedido.setFechaExpiracionReserva(expiracion);
        pedido.setCreatedAt(ahora);

        BigDecimal subtotalProductos = BigDecimal.ZERO;
        for (CarritoItem item : items) {
            BigDecimal precio = item.getPrecioUnitario() != null ? item.getPrecioUnitario()
                    : item.getVarianteProducto().getPrecio();
            BigDecimal lineaSubtotal = precio.multiply(BigDecimal.valueOf(item.getCantidad()));
            subtotalProductos = subtotalProductos.add(lineaSubtotal);

            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setProducto(item.getVarianteProducto().getProducto());
            detalle.setVariante(item.getVarianteProducto());
            detalle.setCantidad(item.getCantidad());
            detalle.setPrecioUnitario(precio);
            detalle.setSubtotal(lineaSubtotal);
            detalle.setCostoUnitarioSnapshot(item.getVarianteProducto().getCosto() != null
                    ? item.getVarianteProducto().getCosto()
                    : BigDecimal.ZERO);
            pedido.getDetalles().add(detalle);
        }

        BigDecimal totalFinal = subtotalProductos.add(costoEnvio);
        if (request.total() != null && request.total().compareTo(BigDecimal.ZERO) > 0) {
            totalFinal = request.total();
        } else if (request.montoTotal() != null && request.montoTotal().compareTo(BigDecimal.ZERO) > 0) {
            totalFinal = request.montoTotal();
        }
        pedido.setTotal(totalFinal);
        pedido = pedidoRepository.save(pedido);

        // Registro de hito en línea de tiempo
        pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                tenant,
                pedido,
                "PENDIENTE",
                "Pedido registrado en el sistema. Reserva de inventario activa."
        ));

        // 9. Registrar Pre-registro de Pago
        Pago pago = new Pago();
        pago.setTenant(tenant);
        pago.setPedido(pedido);
        pago.setMetodoPago(pedido.getMetodoPago());
        pago.setMonto(totalFinal);
        pago.setEstado("PENDIENTE");
        pago.setTransaccionId("TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        pagoRepository.save(pago);

        // 10. Registrar Pre-registro de Envío
        String guiaTracking = "TRK-" + anio + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Envio envio = new Envio();
        envio.setTenant(tenant);
        envio.setPedido(pedido);
        envio.setModalidad(modalidad);
        envio.setDireccionDestino(request.direccionDestino());
        envio.setGuiaTracking(guiaTracking);
        envio.setEstadoEnvio("PENDIENTE");
        envio.setCostoEnvio(costoEnvio);
        envioRepository.save(envio);

        // 11. Vaciar la cesta de compras tras reservar exitosamente
        carritoService.vaciarCarrito(carrito.getId());

        // 12. Construir payload de pago QR simulado
        String qrPayload = String.format("BCP-QR-SAAS|TENANT:%s|ORD:%s|TOTAL:%.2f|EXP:%s",
                tenant.getSubdominio(), pedido.getNumeroPedido(), totalFinal.doubleValue(), expiracion.toString());

        return new CheckoutResponse(
                pedido.getId(),
                pedido.getNumeroPedido(),
                pedido.getTotal(),
                pedido.getFechaExpiracionReserva(),
                qrPayload,
                pedido.getEstado(),
                guiaTracking,
                pedido.getMetodoPago());
    }

    /**
     * Simula la aprobación inmediata del pago (QR o Tarjeta).
     * Pasa el pago a APROBADO, consolida definitivamente la venta deduciendo el
     * stock_fisico
     * y el stock_reservado, y cambia el pedido a 'COMPLETADO'.
     */
    @Auditable(modulo = "PEDIDOS", accion = "CONFIRMAR_PAGO", descripcion = "Confirmación de pago de pedido")
    @Transactional
    public CheckoutResponse confirmarPagoSimulado(UUID pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado."));

        if ("COMPLETADO".equalsIgnoreCase(pedido.getEstado())) {
            log.info("El pedido {} ya se encuentra completado.", pedido.getNumeroPedido());
            Envio envio = envioRepository.findByPedidoId(pedido.getId()).orElse(null);
            return new CheckoutResponse(
                    pedido.getId(),
                    pedido.getNumeroPedido(),
                    pedido.getTotal(),
                    pedido.getFechaExpiracionReserva(),
                    null,
                    pedido.getEstado(),
                    envio != null ? envio.getGuiaTracking() : null,
                    pedido.getMetodoPago());
        }

        if ("CANCELADO_EXPIRADO".equalsIgnoreCase(pedido.getEstado())
                || "CANCELADO".equalsIgnoreCase(pedido.getEstado())
                || (pedido.getFechaExpiracionReserva() != null && pedido.getFechaExpiracionReserva().isBefore(LocalDateTime.now()))) {
            if ("PENDIENTE_PAGO".equalsIgnoreCase(pedido.getEstado())) {
                liberarStockReservadoDePedido(pedido);
                pedido.setEstado("CANCELADO_EXPIRADO");
                pedidoRepository.save(pedido);
            }
            throw new BadRequestException(
                    "El tiempo de reserva de 15 minutos para este pedido ha expirado y el stock fue liberado. Debe generar una nueva orden.");
        }

        // 1. Aprobar pago
        Pago pago = pagoRepository.findFirstByPedidoIdOrderByCreatedAtDesc(pedido.getId())
                .orElseGet(() -> {
                    Pago nuevo = new Pago();
                    nuevo.setTenant(pedido.getTenant());
                    nuevo.setPedido(pedido);
                    nuevo.setMetodoPago(pedido.getMetodoPago());
                    nuevo.setMonto(pedido.getTotal());
                    return nuevo;
                });

        pago.setEstado("APROBADO");
        pago.setTransaccionId("APPR-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        pagoRepository.save(pago);

        // 2. Consolidar stock en la sucursal del pedido con bloqueo pesimista
        Integer sucursalId = pedido.getSucursal() != null ? pedido.getSucursal().getId() : null;
        if (sucursalId != null) {
            for (PedidoDetalle detalle : pedido.getDetalles()) {
                if (detalle.getVariante() != null) {
                    stockSucursalRepository
                            .findBySucursalAndVarianteForUpdate(sucursalId, detalle.getVariante().getId(), pedido.getTenant().getId())
                            .ifPresent(stock -> {
                                int stockAnterior = stock.getStockFisico();
                                stock.consolidarVenta(detalle.getCantidad());
                                stockSucursalRepository.save(stock);
                                int stockNuevo = stock.getStockFisico();

                                kardexService.registrarMovimiento(
                                        pedido.getTenant(),
                                        stock.getSucursal(),
                                        detalle.getVariante(),
                                        pedido.getVendedor(),
                                        "VENTA",
                                        detalle.getCantidad(),
                                        stockAnterior,
                                        stockNuevo,
                                        pedido.getNumeroPedido(),
                                        "Venta e-commerce confirmada - Pedido " + pedido.getNumeroPedido()
                                );
                            });
                }
            }
        }

        // 3. Completar Pedido y avanzar Envío
        pedido.setEstado("COMPLETADO");
        pedidoRepository.save(pedido);

        Envio envio = envioRepository.findByPedidoId(pedido.getId()).orElse(null);
        if (envio != null) {
            envio.setEstadoEnvio("PREPARACION");
            envioRepository.save(envio);
        }

        // Registrar hitos en historial
        pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                pedido.getTenant(),
                pedido,
                "PAGADO",
                "Pago confirmado satisfactoriamente."
        ));
        pedidoHistorialEstadoRepository.save(new PedidoHistorialEstado(
                pedido.getTenant(),
                pedido,
                "EN_PREPARACION",
                "Tu orden ha entrado en preparación para despacho o retiro."
        ));

        // 4. Actualizar CLV del cliente si aplica
        if (pedido.getCliente() != null) {
            Cliente cliente = pedido.getCliente();
            BigDecimal clvActual = cliente.getClvAcumulado() != null ? cliente.getClvAcumulado() : BigDecimal.ZERO;
            cliente.setClvAcumulado(clvActual.add(pedido.getTotal()));
            clienteRepository.save(cliente);
        }

        log.info("Pago confirmado exitosamente para el pedido {}", pedido.getNumeroPedido());

        return new CheckoutResponse(
                pedido.getId(),
                pedido.getNumeroPedido(),
                pedido.getTotal(),
                pedido.getFechaExpiracionReserva(),
                null,
                pedido.getEstado(),
                envio != null ? envio.getGuiaTracking() : null,
                pedido.getMetodoPago());
    }

    private boolean tieneStockSuficiente(Integer sucursalId, List<CarritoItem> items, UUID tenantId) {
        for (CarritoItem item : items) {
            int disponible = stockSucursalRepository
                    .findBySucursalIdAndVarianteProductoId(sucursalId, item.getVarianteProducto().getId())
                    .map(StockSucursal::getStockDisponible)
                    .orElse(0);
            if (disponible < item.getCantidad()) {
                return false;
            }
        }
        return true;
    }

    private void liberarStockReservadoDePedido(Pedido pedido) {
        Integer sucursalId = pedido.getSucursal() != null ? pedido.getSucursal().getId() : null;
        if (sucursalId != null) {
            for (PedidoDetalle detalle : pedido.getDetalles()) {
                if (detalle.getVariante() != null) {
                    stockSucursalRepository
                            .findBySucursalAndVarianteForUpdate(sucursalId, detalle.getVariante().getId(), pedido.getTenant().getId())
                            .ifPresent(stock -> {
                                stock.liberar(detalle.getCantidad());
                                stockSucursalRepository.save(stock);
                                log.debug("Liberadas {} unidades de variante {} en sucursal {}",
                                        detalle.getCantidad(), detalle.getVariante().getNombreVariante(), sucursalId);
                            });
                }
            }
        }
    }
}
