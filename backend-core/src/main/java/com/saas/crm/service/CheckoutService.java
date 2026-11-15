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

    /**
     * Procesa la reserva de inventario atómica y crea la orden en estado
     * PENDIENTE_PAGO.
     */
    @Auditable(modulo = "PEDIDOS", accion = "CHECKOUT_ECOMMERCE", descripcion = "Checkout ecommerce en línea")
    @Transactional
    public CheckoutResponse procesarCheckout(UUID tenantId, String sessionToken, Usuario usuarioAuth,
            CheckoutRequest request) {
        log.info("Iniciando checkout transaccional para tenant {} y session {}", tenantId, sessionToken);

        // 1. Validar sucursal activa
        Sucursal sucursal = sucursalRepository.findByIdAndTenantId(request.sucursalId(), tenantId)
                .orElseThrow(() -> new BadRequestException(
                        "La sucursal seleccionada no existe o no pertenece a este comercio."));

        if (!Boolean.TRUE.equals(sucursal.getActivo())) {
            throw new BadRequestException("La sucursal seleccionada se encuentra inactiva.");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado."));

        // 2. Obtener carrito y validar ítems
        String effectiveSessionToken = (request.sessionToken() != null && !request.sessionToken().isBlank())
                ? request.sessionToken()
                : sessionToken;

        Carrito carrito = carritoRepository.findByTenantIdAndSessionToken(tenantId, effectiveSessionToken)
                .orElseThrow(() -> new BadRequestException("No se encontró una cesta de compras activa."));

        List<CarritoItem> items = carritoItemRepository.findByCarritoId(carrito.getId());
        if (items.isEmpty()) {
            throw new BadRequestException("La cesta de compra está vacía.");
        }

        // 3. Validar stock disponible para todos los ítems antes de reservar con bloqueo pesimista
        for (CarritoItem item : items) {
            VarianteProducto var = item.getVarianteProducto();
            StockSucursal stock = stockSucursalRepository
                    .findBySucursalAndVarianteForUpdate(sucursal.getId(), var.getId(), tenantId)
                    .orElseThrow(() -> new BadRequestException(
                            "Sin disponibilidad de inventario para '" + var.getNombreVariante() + "' en "
                                    + sucursal.getNombre()));

            if (stock.getStockDisponible() < item.getCantidad()) {
                throw new BadRequestException("Stock insuficiente para '" + var.getNombreVariante() +
                        "'. Disponible: " + stock.getStockDisponible() + ", Solicitado: " + item.getCantidad());
            }
        }

        // 4. Reserva Atómica en StockSucursal (incrementar stock_reservado)
        for (CarritoItem item : items) {
            VarianteProducto var = item.getVarianteProducto();
            StockSucursal stock = stockSucursalRepository
                    .findBySucursalAndVarianteForUpdate(sucursal.getId(), var.getId(), tenantId)
                    .orElseThrow();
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
        if (emailClean != null) {
            cliente = clienteRepository.findByTenantIdAndEmail(tenantId, emailClean).orElse(null);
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
            nuevo.setClvAcumulado(BigDecimal.ZERO);
            nuevo.setActivo(true);
            cliente = clienteRepository.save(nuevo);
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
        String modalidad = request.modalidadEnvio() != null ? request.modalidadEnvio().toUpperCase().trim()
                : "RETIRO_SUCURSAL";
        if ("DELIVERY_DOMICILIO".equals(modalidad)) {
            costoEnvio = new BigDecimal("15.00");
        }

        // 8. Crear Pedido en estado PENDIENTE_PAGO con reserva de 15 minutos
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime expiracion = ahora.plusMinutes(15);

        Pedido pedido = new Pedido();
        pedido.setTenant(tenant);
        pedido.setSucursal(sucursal);
        pedido.setSucursalOrigen(sucursal);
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
                || "CANCELADO".equalsIgnoreCase(pedido.getEstado())) {
            throw new BadRequestException(
                    "El tiempo de reserva de este pedido ha expirado. Debe generar una nueva orden.");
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
}
