package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.ecommerce.CheckoutRequest;
import com.saas.crm.dto.ecommerce.CheckoutResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    private CarritoRepository carritoRepository;
    @Mock
    private CarritoItemRepository carritoItemRepository;
    @Mock
    private StockSucursalRepository stockSucursalRepository;
    @Mock
    private SucursalRepository sucursalRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private PagoRepository pagoRepository;
    @Mock
    private EnvioRepository envioRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private CarritoService carritoService;
    @Mock
    private KardexService kardexService;
    @Mock
    private PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository;

    @InjectMocks
    private CheckoutService checkoutService;

    private UUID tenantId;
    private Tenant tenant;
    private Sucursal sucursalPrincipal;
    private Sucursal sucursalSecundaria;
    private Producto producto;
    private VarianteProducto variante;
    private Carrito carrito;
    private CarritoItem carritoItem;
    private StockSucursal stockSucursalPrincipal;
    private StockSucursal stockSucursalSecundaria;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Acme Corp");
        tenant.setSubdominio("acmecorp");
        tenant.setActivo(true);

        sucursalPrincipal = new Sucursal();
        sucursalPrincipal.setId(1);
        sucursalPrincipal.setTenant(tenant);
        sucursalPrincipal.setNombre("Sucursal Principal");
        sucursalPrincipal.setActivo(true);

        sucursalSecundaria = new Sucursal();
        sucursalSecundaria.setId(2);
        sucursalSecundaria.setTenant(tenant);
        sucursalSecundaria.setNombre("Sucursal Sur");
        sucursalSecundaria.setActivo(true);

        producto = new Producto();
        producto.setId(UUID.randomUUID());
        producto.setTenant(tenant);
        producto.setNombre("Licuadora Smart");
        producto.setActivo(true);

        variante = new VarianteProducto();
        variante.setId(UUID.randomUUID());
        variante.setTenant(tenant);
        variante.setProducto(producto);
        variante.setNombreVariante("Estándar");
        variante.setPrecio(new BigDecimal("250.00"));
        variante.setCosto(new BigDecimal("150.00"));
        variante.setActivo(true);

        carrito = new Carrito();
        carrito.setId(UUID.randomUUID());
        carrito.setTenant(tenant);
        carrito.setSessionToken("sess-test-token");

        carritoItem = new CarritoItem();
        carritoItem.setId(101L);
        carritoItem.setCarrito(carrito);
        carritoItem.setVarianteProducto(variante);
        carritoItem.setCantidad(2);
        carritoItem.setPrecioUnitario(new BigDecimal("250.00"));

        stockSucursalPrincipal = new StockSucursal();
        stockSucursalPrincipal.setId(1L);
        stockSucursalPrincipal.setTenant(tenant);
        stockSucursalPrincipal.setSucursal(sucursalPrincipal);
        stockSucursalPrincipal.setVarianteProducto(variante);
        stockSucursalPrincipal.setStockFisico(10);
        stockSucursalPrincipal.setStockReservado(0);
        stockSucursalPrincipal.setStockMinimo(2);

        stockSucursalSecundaria = new StockSucursal();
        stockSucursalSecundaria.setId(2L);
        stockSucursalSecundaria.setTenant(tenant);
        stockSucursalSecundaria.setSucursal(sucursalSecundaria);
        stockSucursalSecundaria.setVarianteProducto(variante);
        stockSucursalSecundaria.setStockFisico(0);
        stockSucursalSecundaria.setStockReservado(0);
        stockSucursalSecundaria.setStockMinimo(2);
    }

    @Test
    @DisplayName("Reservar stock exitoso: RETIRO_SUCURSAL + QR")
    void testCheckoutRetiroSucursalConQR() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 1, "Carlos Mendez", "carlos@test.com", "70011223", "1234567",
                "RETIRO_SUCURSAL", null, "QR", "sess-test-token", new BigDecimal("500.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(1, tenantId)).thenReturn(Optional.of(sucursalPrincipal));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId)).thenReturn(Optional.of(stockSucursalPrincipal));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(5L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CheckoutResponse resp = checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req);

        assertThat(resp).isNotNull();
        assertThat(resp.estado()).isEqualTo("PENDIENTE_PAGO");
        assertThat(resp.metodoPago()).isEqualTo("QR");
        assertThat(resp.total()).isEqualByComparingTo("500.00");
        assertThat(stockSucursalPrincipal.getStockReservado()).isEqualTo(2);
        assertThat(stockSucursalPrincipal.getStockDisponible()).isEqualTo(8);

        verify(carritoService).vaciarCarrito(carrito.getId());
        verify(pagoRepository).save(any(Pago.class));
        verify(envioRepository).save(any(Envio.class));
    }

    @Test
    @DisplayName("Reservar stock exitoso: RETIRO_SUCURSAL + TARJETA")
    void testCheckoutRetiroSucursalConTarjeta() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 1, "Carlos Mendez", "carlos@test.com", "70011223", "1234567",
                "RETIRO_SUCURSAL", null, "TARJETA", "sess-test-token", new BigDecimal("500.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(1, tenantId)).thenReturn(Optional.of(sucursalPrincipal));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId)).thenReturn(Optional.of(stockSucursalPrincipal));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(5L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CheckoutResponse resp = checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req);

        assertThat(resp).isNotNull();
        assertThat(resp.estado()).isEqualTo("PENDIENTE_PAGO");
        assertThat(resp.metodoPago()).isEqualTo("TARJETA");
        assertThat(resp.total()).isEqualByComparingTo("500.00");
        assertThat(stockSucursalPrincipal.getStockReservado()).isEqualTo(2);

        verify(carritoService).vaciarCarrito(carrito.getId());
    }

    @Test
    @DisplayName("Reservar stock exitoso: DELIVERY_DOMICILIO + QR (aplica costo de despacho)")
    void testCheckoutDeliveryConQR() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 1, "Ana Rios", "ana@test.com", "76543210", "8765432",
                "DELIVERY_DOMICILIO", "Av. San Martin #450", "QR", "sess-test-token", new BigDecimal("515.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(1, tenantId)).thenReturn(Optional.of(sucursalPrincipal));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId)).thenReturn(Optional.of(stockSucursalPrincipal));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(10L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CheckoutResponse resp = checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req);

        assertThat(resp).isNotNull();
        assertThat(resp.estado()).isEqualTo("PENDIENTE_PAGO");
        assertThat(resp.metodoPago()).isEqualTo("QR");
        assertThat(resp.total()).isEqualByComparingTo("515.00");
        assertThat(resp.guiaTracking()).startsWith("TRK-");

        verify(envioRepository).save(argThat(envio -> 
                "DELIVERY_DOMICILIO".equals(envio.getModalidad()) &&
                envio.getCostoEnvio().compareTo(new BigDecimal("15.00")) == 0 &&
                "Av. San Martin #450".equals(envio.getDireccionDestino())
        ));
    }

    @Test
    @DisplayName("Reservar stock exitoso: DELIVERY_DOMICILIO + TARJETA")
    void testCheckoutDeliveryConTarjeta() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 1, "Ana Rios", "ana@test.com", "76543210", "8765432",
                "DELIVERY_DOMICILIO", "Av. Cristo Redentor #100", "TARJETA", "sess-test-token", new BigDecimal("515.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(1, tenantId)).thenReturn(Optional.of(sucursalPrincipal));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId)).thenReturn(Optional.of(stockSucursalPrincipal));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(11L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CheckoutResponse resp = checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req);

        assertThat(resp).isNotNull();
        assertThat(resp.estado()).isEqualTo("PENDIENTE_PAGO");
        assertThat(resp.metodoPago()).isEqualTo("TARJETA");
        assertThat(stockSucursalPrincipal.getStockReservado()).isEqualTo(2);
    }

    @Test
    @DisplayName("DELIVERY_DOMICILIO busca automáticamente sucursal con stock si la solicitada no tiene inventario")
    void testCheckoutDeliveryAutoSeleccionaBranchConStock() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 2, "Ana Rios", "ana@test.com", "76543210", "8765432",
                "DELIVERY_DOMICILIO", "Av. Banzer Km 8", "QR", "sess-test-token", new BigDecimal("515.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(2, tenantId)).thenReturn(Optional.of(sucursalSecundaria));

        // Sucursal 2 no tiene stock
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(2, variante.getId())).thenReturn(Optional.of(stockSucursalSecundaria));

        // Búsqueda en otras sucursales activas: Sucursal 1 sí tiene stock
        when(sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId)).thenReturn(List.of(sucursalPrincipal, sucursalSecundaria));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId)).thenReturn(Optional.of(stockSucursalPrincipal));

        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(20L);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido p = inv.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CheckoutResponse resp = checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req);

        assertThat(resp).isNotNull();
        assertThat(resp.estado()).isEqualTo("PENDIENTE_PAGO");
        assertThat(stockSucursalPrincipal.getStockReservado()).isEqualTo(2);
    }

    @Test
    @DisplayName("RETIRO_SUCURSAL con stock insuficiente arroja BadRequestException con mensaje descriptivo y alternativas")
    void testCheckoutRetiroSinStockLanzaErrorDescriptivo() {
        CheckoutRequest req = new CheckoutRequest(
                "acmecorp", 2, "Pedro Soliz", "pedro@test.com", "71122334", "1122334",
                "RETIRO_SUCURSAL", null, "QR", "sess-test-token", new BigDecimal("500.00"), null
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(carritoRepository.findByTenantIdAndSessionToken(tenantId, "sess-test-token")).thenReturn(Optional.of(carrito));
        when(carritoItemRepository.findByCarritoId(carrito.getId())).thenReturn(List.of(carritoItem));
        when(sucursalRepository.findByIdAndTenantId(2, tenantId)).thenReturn(Optional.of(sucursalSecundaria));

        // Sucursal 2 tiene disponible = 0
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(2, variante.getId())).thenReturn(Optional.of(stockSucursalSecundaria));
        // Sucursal 1 tiene stock
        when(sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId)).thenReturn(List.of(sucursalPrincipal, sucursalSecundaria));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoId(1, variante.getId())).thenReturn(Optional.of(stockSucursalPrincipal));

        assertThatThrownBy(() -> checkoutService.procesarCheckout(tenantId, "sess-test-token", null, req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Stock insuficiente para 'Estándar' en la sucursal Sucursal Sur")
                .hasMessageContaining("Disponible: 0, Solicitado: 2")
                .hasMessageContaining("Disponible para retiro en: Sucursal Principal");
    }

    @Test
    @DisplayName("Confirmar pago de pedido expirado arroja BadRequestException y libera reserva")
    void testConfirmarPagoPedidoExpirado() {
        UUID pedidoId = UUID.randomUUID();
        Pedido pedido = new Pedido();
        pedido.setId(pedidoId);
        pedido.setTenant(tenant);
        pedido.setSucursal(sucursalPrincipal);
        pedido.setEstado("PENDIENTE_PAGO");
        pedido.setFechaExpiracionReserva(LocalDateTime.now().minusMinutes(5)); // Expiró hace 5 min

        PedidoDetalle detalle = new PedidoDetalle();
        detalle.setPedido(pedido);
        detalle.setVariante(variante);
        detalle.setCantidad(2);
        pedido.setDetalles(List.of(detalle));

        stockSucursalPrincipal.setStockReservado(2);

        when(pedidoRepository.findById(pedidoId)).thenReturn(Optional.of(pedido));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId))
                .thenReturn(Optional.of(stockSucursalPrincipal));

        assertThatThrownBy(() -> checkoutService.confirmarPagoSimulado(pedidoId))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ha expirado y el stock fue liberado");

        assertThat(pedido.getEstado()).isEqualTo("CANCELADO_EXPIRADO");
        assertThat(stockSucursalPrincipal.getStockReservado()).isEqualTo(0);
        verify(pedidoRepository).save(pedido);
    }
}
