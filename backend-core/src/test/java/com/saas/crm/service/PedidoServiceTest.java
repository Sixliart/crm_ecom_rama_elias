package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.pedido.PedidoCreateRequest;
import com.saas.crm.dto.pedido.PedidoDetailResponse;
import com.saas.crm.dto.pedido.PedidoItemRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private PedidoDetalleRepository pedidoDetalleRepository;
    @Mock
    private SucursalRepository sucursalRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private VarianteProductoRepository varianteProductoRepository;
    @Mock
    private StockSucursalRepository stockSucursalRepository;
    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private PedidoService pedidoService;

    private UUID tenantId;
    private Tenant tenant;
    private Usuario usuarioVendedor;
    private Sucursal sucursalActiva;
    private Sucursal sucursalInactiva;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Test");

        usuarioVendedor = new Usuario();
        usuarioVendedor.setId(UUID.randomUUID());
        usuarioVendedor.setNombreCompleto("Vendedor Test");
        usuarioVendedor.setEmail("vendedor@test.com");
        usuarioVendedor.setTenant(tenant);

        sucursalActiva = new Sucursal();
        sucursalActiva.setId(1);
        sucursalActiva.setNombre("Sucursal Central");
        sucursalActiva.setActivo(true);
        sucursalActiva.setTenant(tenant);

        sucursalInactiva = new Sucursal();
        sucursalInactiva.setId(2);
        sucursalInactiva.setNombre("Sucursal Clausurada");
        sucursalInactiva.setActivo(false);
        sucursalInactiva.setTenant(tenant);
    }

    @Test
    @DisplayName("crearPedido lanza BadRequestException si la sucursal no existe")
    void crearPedido_sucursalInexistente_lanzaBadRequestException() {
        when(sucursalRepository.findByIdAndTenantId(eq(99), eq(tenantId)))
                .thenReturn(Optional.empty());

        PedidoCreateRequest request = new PedidoCreateRequest(
                99, null, "EFECTIVO", List.of(new PedidoItemRequest(UUID.randomUUID(), 1, BigDecimal.TEN))
        );

        assertThatThrownBy(() -> pedidoService.crearPedido(tenantId, usuarioVendedor, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No se pueden emitir pedidos en una sucursal inactiva.");
    }

    @Test
    @DisplayName("crearPedido lanza BadRequestException si la sucursal está inactiva (activo == false)")
    void crearPedido_sucursalInactiva_lanzaBadRequestException() {
        when(sucursalRepository.findByIdAndTenantId(eq(2), eq(tenantId)))
                .thenReturn(Optional.of(sucursalInactiva));

        PedidoCreateRequest request = new PedidoCreateRequest(
                2, null, "EFECTIVO", List.of(new PedidoItemRequest(UUID.randomUUID(), 1, BigDecimal.TEN))
        );

        assertThatThrownBy(() -> pedidoService.crearPedido(tenantId, usuarioVendedor, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("No se pueden emitir pedidos en una sucursal inactiva.");
    }

    @Test
    @DisplayName("crearPedido lanza BadRequestException si el stock disponible es insuficiente")
    void crearPedido_stockInsuficiente_lanzaBadRequestException() {
        UUID varianteId = UUID.randomUUID();

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId)))
                .thenReturn(Optional.of(sucursalActiva));
        when(tenantRepository.findById(tenantId))
                .thenReturn(Optional.of(tenant));

        VarianteProducto variante = new VarianteProducto();
        variante.setId(varianteId);
        variante.setNombreVariante("Zapatillas Negras 42");
        variante.setPrecio(new BigDecimal("150.00"));

        when(varianteProductoRepository.findByIdAndTenantId(eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(variante));

        StockSucursal stock = new StockSucursal();
        stock.setSucursal(sucursalActiva);
        stock.setVarianteProducto(variante);
        stock.setStockFisico(2);
        stock.setStockReservado(1); // disponible = 2 - 1 = 1

        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoIdAndTenantId(eq(1), eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(stock));

        PedidoCreateRequest request = new PedidoCreateRequest(
                1, null, "EFECTIVO", List.of(new PedidoItemRequest(varianteId, 3, new BigDecimal("150.00")))
        );

        assertThatThrownBy(() -> pedidoService.crearPedido(tenantId, usuarioVendedor, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Stock insuficiente");

        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("crearPedido emite pedido exitosamente y descuenta stock físico")
    void crearPedido_exitoso_descuentaStockYPersiste() {
        UUID varianteId = UUID.randomUUID();
        UUID pedidoId = UUID.randomUUID();

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId)))
                .thenReturn(Optional.of(sucursalActiva));
        when(tenantRepository.findById(tenantId))
                .thenReturn(Optional.of(tenant));

        Producto prod = new Producto();
        prod.setId(UUID.randomUUID());
        prod.setNombre("Laptop Pro");

        VarianteProducto variante = new VarianteProducto();
        variante.setId(varianteId);
        variante.setProducto(prod);
        variante.setNombreVariante("16GB RAM");
        variante.setPrecio(new BigDecimal("1200.00"));

        when(varianteProductoRepository.findByIdAndTenantId(eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(variante));

        StockSucursal stock = new StockSucursal();
        stock.setSucursal(sucursalActiva);
        stock.setVarianteProducto(variante);
        stock.setStockFisico(10);
        stock.setStockReservado(0); // disponible = 10

        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoIdAndTenantId(eq(1), eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(stock));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(5L);
        when(pedidoRepository.existsByTenantIdAndNumeroPedido(eq(tenantId), anyString())).thenReturn(false);

        Pedido saved = new Pedido();
        saved.setId(pedidoId);
        saved.setTenant(tenant);
        saved.setSucursal(sucursalActiva);
        saved.setVendedor(usuarioVendedor);
        saved.setNumeroPedido("PED-2026-006");
        saved.setTotal(new BigDecimal("2400.00"));
        saved.setEstado("COMPLETADO");

        when(pedidoRepository.save(any(Pedido.class))).thenReturn(saved);
        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId))).thenReturn(Optional.of(saved));
        when(pedidoDetalleRepository.findByPedidoIdWithRelations(pedidoId)).thenReturn(List.of());

        PedidoCreateRequest request = new PedidoCreateRequest(
                1, null, "EFECTIVO", List.of(new PedidoItemRequest(varianteId, 2, new BigDecimal("1200.00")))
        );

        PedidoDetailResponse response = pedidoService.crearPedido(tenantId, usuarioVendedor, request);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(pedidoId);
        assertThat(response.numeroPedido()).isEqualTo("PED-2026-006");
        assertThat(response.total()).isEqualTo(new BigDecimal("2400.00"));

        // Se descuentan 2 unidades del stock físico
        assertThat(stock.getStockFisico()).isEqualTo(8);
        verify(stockSucursalRepository).save(stock);
        verify(pedidoRepository).save(any(Pedido.class));
    }

    @Test
    @DisplayName("cancelarPedido lanza ResponseStatusException NOT_FOUND si el pedido no existe")
    void cancelarPedido_inexistente_lanzaNotFound() {
        UUID pedidoId = UUID.randomUUID();
        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> pedidoService.cancelarPedido(tenantId, pedidoId))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Pedido no encontrado.");
    }

    @Test
    @DisplayName("cancelarPedido lanza BadRequestException si el pedido ya está CANCELADO")
    void cancelarPedido_yaCancelado_lanzaBadRequestException() {
        UUID pedidoId = UUID.randomUUID();
        Pedido pedido = new Pedido();
        pedido.setId(pedidoId);
        pedido.setTenant(tenant);
        pedido.setEstado("CANCELADO");

        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId)))
                .thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> pedidoService.cancelarPedido(tenantId, pedidoId))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("El pedido ya se encuentra cancelado.");

        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    @DisplayName("cancelarPedido exitoso revierte stock físico y clv acumulado")
    void cancelarPedido_exitoso_revierteStockYClv() {
        UUID pedidoId = UUID.randomUUID();
        UUID varianteId = UUID.randomUUID();

        Cliente cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setRazonSocialONombre("Cliente VIP");
        cliente.setClvAcumulado(new BigDecimal("1500.00"));

        VarianteProducto variante = new VarianteProducto();
        variante.setId(varianteId);
        variante.setNombreVariante("Variante 1");
        variante.setPrecio(new BigDecimal("250.00"));

        StockSucursal stock = new StockSucursal();
        stock.setSucursal(sucursalActiva);
        stock.setVarianteProducto(variante);
        stock.setStockFisico(5);

        Pedido pedido = new Pedido();
        pedido.setId(pedidoId);
        pedido.setTenant(tenant);
        pedido.setSucursal(sucursalActiva);
        pedido.setCliente(cliente);
        pedido.setNumeroPedido("PED-2026-010");
        pedido.setTotal(new BigDecimal("500.00"));
        pedido.setEstado("COMPLETADO");
        pedido.setMetodoPago("QR");

        PedidoDetalle detalle = new PedidoDetalle();
        detalle.setId(1L);
        detalle.setPedido(pedido);
        detalle.setVariante(variante);
        detalle.setCantidad(2);
        detalle.setPrecioUnitario(new BigDecimal("250.00"));
        detalle.setSubtotal(new BigDecimal("500.00"));

        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId)))
                .thenReturn(Optional.of(pedido));
        when(pedidoDetalleRepository.findByPedidoIdWithRelations(eq(pedidoId)))
                .thenReturn(List.of(detalle));
        when(stockSucursalRepository.findBySucursalIdAndVarianteProductoIdAndTenantId(eq(1), eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(stock));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PedidoDetailResponse response = pedidoService.cancelarPedido(tenantId, pedidoId);

        assertThat(response).isNotNull();
        assertThat(response.estado()).isEqualTo("CANCELADO");
        assertThat(response.metodoPago()).isEqualTo("QR");

        // Stock físico incrementado: 5 + 2 = 7
        assertThat(stock.getStockFisico()).isEqualTo(7);
        verify(stockSucursalRepository).save(stock);

        // CLV acumulado descontado: 1500 - 500 = 1000
        assertThat(cliente.getClvAcumulado()).isEqualByComparingTo(new BigDecimal("1000.00"));
        verify(clienteRepository).save(cliente);

        verify(pedidoRepository).save(pedido);
    }

    @Test
    @DisplayName("obtenerPedidoPorId prioriza nombre y datos del comprador web sobre Cliente General")
    void obtenerPedidoPorId_priorizaDatosCompradorWeb() {
        UUID pedidoId = UUID.randomUUID();
        Pedido pedido = new Pedido();
        pedido.setId(pedidoId);
        pedido.setTenant(tenant);
        pedido.setNumeroPedido("WEB-2026-0001");
        pedido.setTotal(new BigDecimal("150.00"));
        pedido.setEstado("PENDIENTE_PAGO");
        pedido.setMetodoPago("QR");
        pedido.setNombreComprador("Ana Gómez");
        pedido.setEmailComprador("ana.gomez@test.com");
        pedido.setTelefonoComprador("+591 71234567");
        pedido.setCiNitComprador("8765432");

        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId)))
                .thenReturn(Optional.of(pedido));
        when(pedidoDetalleRepository.findByPedidoIdWithRelations(eq(pedidoId)))
                .thenReturn(List.of());

        PedidoDetailResponse response = pedidoService.obtenerPedidoPorId(tenantId, pedidoId);

        assertThat(response).isNotNull();
        assertThat(response.clienteNombre()).isEqualTo("Ana Gómez");
        assertThat(response.clienteEmail()).isEqualTo("ana.gomez@test.com");
        assertThat(response.clienteTelefono()).isEqualTo("+591 71234567");
        assertThat(response.clienteCiNit()).isEqualTo("8765432");
        assertThat(response.nombreComprador()).isEqualTo("Ana Gómez");
        assertThat(response.emailComprador()).isEqualTo("ana.gomez@test.com");
    }

    @Test
    @DisplayName("contarPedidosPendientes consulta correctamente pedidos en PENDIENTE y PENDIENTE_PAGO")
    void contarPedidosPendientes_retornaConteo() {
        when(pedidoRepository.countPendientesByTenantId(eq(tenantId))).thenReturn(12L);

        long pendientes = pedidoService.contarPedidosPendientes(tenantId);

        assertThat(pendientes).isEqualTo(12L);
        verify(pedidoRepository).countPendientesByTenantId(tenantId);
    }
}
