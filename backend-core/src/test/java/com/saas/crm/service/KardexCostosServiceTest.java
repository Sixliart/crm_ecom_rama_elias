package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.inventario.*;
import com.saas.crm.dto.pedido.*;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests unitarios para verificar:
 *   1. Que CatalogoService.actualizarVariante persiste costo y proveedorReferencia correctamente.
 *   2. Que PedidoService.crearPedido registra movimiento VENTA en KardexService.
 *   3. Que PedidoService.cancelarPedido (estado COMPLETADO) registra movimiento ANULACION_VENTA en KardexService.
 */
@ExtendWith(MockitoExtension.class)
class KardexCostosServiceTest {

    // ─────────────────────── Mocks para CatalogoService ───────────────────────

    @Mock private ProductoRepository productoRepository;
    @Mock private VarianteProductoRepository varianteProductoRepository;
    @Mock private StockSucursalRepository stockSucursalRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private SucursalRepository sucursalRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private KardexService kardexService;

    @InjectMocks
    private CatalogoService catalogoService;

    // ─────────────────────── Mocks adicionales para PedidoService ─────────────

    @Mock private PedidoRepository pedidoRepository;
    @Mock private PedidoDetalleRepository pedidoDetalleRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private PagoRepository pagoRepository;

    // PedidoService se instancia manualmente para reutilizar los mismos mocks.
    private PedidoService pedidoService;

    // ─────────────────────── Entidades compartidas ─────────────────────────────

    private UUID tenantId;
    private Tenant tenant;
    private Usuario usuario;
    private Sucursal sucursal;
    private Producto producto;
    private VarianteProducto variante;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa KardexCostos Test");

        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setNombreCompleto("Vendedor Test");
        usuario.setEmail("vendedor@test.com");
        usuario.setTenant(tenant);

        sucursal = new Sucursal();
        sucursal.setId(1);
        sucursal.setNombre("Sucursal Central");
        sucursal.setActivo(true);
        sucursal.setTenant(tenant);

        producto = new Producto();
        producto.setId(UUID.randomUUID());
        producto.setNombre("Producto Test");
        producto.setActivo(true);
        producto.setTenant(tenant);

        variante = new VarianteProducto();
        variante.setId(UUID.randomUUID());
        variante.setTenant(tenant);
        variante.setProducto(producto);
        variante.setSku("SKU-TEST-001");
        variante.setNombreVariante("Variante Base");
        variante.setPrecio(new BigDecimal("100.00"));
        variante.setCosto(new BigDecimal("50.00"));
        variante.setProveedorReferencia("Proveedor Anterior");
        variante.setActivo(true);

        // Instanciamos PedidoService manualmente con los mismos mocks que @InjectMocks resuelve para CatalogoService.
        pedidoService = new PedidoService(
                pedidoRepository,
                pedidoDetalleRepository,
                sucursalRepository,
                clienteRepository,
                varianteProductoRepository,
                stockSucursalRepository,
                tenantRepository,
                pagoRepository,
                kardexService
        );
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Test 1 — actualizarVariante_persisteCosto
    // ══════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("actualizarVariante: persiste costo y proveedorReferencia correctamente vía ArgumentCaptor")
    void actualizarVariante_persisteCosto() {
        // Arrange
        UUID varianteId = variante.getId();
        VarianteUpdateRequest request = new VarianteUpdateRequest(
                "Variante Actualizada",
                new BigDecimal("120.00"),
                new BigDecimal("15.50"),
                "Proveedor Test",
                true
        );

        // CatalogoService.actualizarVariante llama a varianteProductoRepository.findById(varianteId)
        // y filtra por tenantId en memoria.
        when(varianteProductoRepository.findById(varianteId))
                .thenReturn(Optional.of(variante));

        // El save devuelve la misma entidad modificada
        when(varianteProductoRepository.save(any(VarianteProducto.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // stockSucursalRepository.findByVarianteProductoIdAndTenantId es llamado en toVarianteResponse
        when(stockSucursalRepository.findByVarianteProductoIdAndTenantId(eq(varianteId), eq(tenantId)))
                .thenReturn(List.of());

        // Act
        VarianteResponse response = catalogoService.actualizarVariante(tenantId, varianteId, request);

        // Assert — verificar con ArgumentCaptor que save recibió la entidad con los valores correctos
        ArgumentCaptor<VarianteProducto> captor = ArgumentCaptor.forClass(VarianteProducto.class);
        verify(varianteProductoRepository).save(captor.capture());

        VarianteProducto guardada = captor.getValue();
        assertThat(guardada.getCosto())
                .as("El costo debe persistirse como 15.50")
                .isEqualByComparingTo(new BigDecimal("15.50"));
        assertThat(guardada.getProveedorReferencia())
                .as("El proveedorReferencia debe persistirse como 'Proveedor Test'")
                .isEqualTo("Proveedor Test");
        assertThat(guardada.getNombreVariante()).isEqualTo("Variante Actualizada");
        assertThat(guardada.getPrecio()).isEqualByComparingTo(new BigDecimal("120.00"));
        assertThat(guardada.getActivo()).isTrue();

        // Verificar también la respuesta devuelta
        assertThat(response).isNotNull();
        assertThat(response.costo()).isEqualByComparingTo(new BigDecimal("15.50"));
        assertThat(response.proveedorReferencia()).isEqualTo("Proveedor Test");
    }

    @Test
    @DisplayName("actualizarVariante: cuando costo es null, persiste BigDecimal.ZERO (no null)")
    void actualizarVariante_costoNull_persisteCero() {
        UUID varianteId = variante.getId();
        VarianteUpdateRequest request = new VarianteUpdateRequest(
                "Variante Sin Costo",
                new BigDecimal("80.00"),
                null,       // costo null → debe guardarse como ZERO
                null,       // proveedorReferencia null → debe guardarse como null
                true
        );

        when(varianteProductoRepository.findById(varianteId))
                .thenReturn(Optional.of(variante));
        when(varianteProductoRepository.save(any(VarianteProducto.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(stockSucursalRepository.findByVarianteProductoIdAndTenantId(eq(varianteId), eq(tenantId)))
                .thenReturn(List.of());

        catalogoService.actualizarVariante(tenantId, varianteId, request);

        ArgumentCaptor<VarianteProducto> captor = ArgumentCaptor.forClass(VarianteProducto.class);
        verify(varianteProductoRepository).save(captor.capture());

        VarianteProducto guardada = captor.getValue();
        assertThat(guardada.getCosto())
                .as("Cuando costo es null, debe persistirse como BigDecimal.ZERO")
                .isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(guardada.getProveedorReferencia())
                .as("Cuando proveedorReferencia es null, debe persistirse como null")
                .isNull();
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Test 2 — crearYCancelarPedido_registraKardexVentaYAnulacion
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Verifica de manera integral que:
     *  a) crearPedido llama a KardexService.registrarMovimiento con tipoMovimiento="VENTA"
     *  b) cancelarPedido (pedido en estado COMPLETADO) llama a registrarMovimiento con "ANULACION_VENTA"
     *
     * KardexService está inyectado como dependencia en PedidoService y es completamente
     * mockeable con @Mock / @InjectMocks (patrón confirmado en PedidoServiceTest existente).
     */
    @Test
    @DisplayName("crearPedido registra VENTA en Kardex; cancelarPedido (COMPLETADO) registra ANULACION_VENTA en Kardex")
    void crearYCancelarPedido_registraKardexVentaYAnulacion() {
        UUID varianteId = variante.getId();
        UUID pedidoId = UUID.randomUUID();

        // ── Setup para crearPedido ──────────────────────────────────────────

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId)))
                .thenReturn(Optional.of(sucursal));
        when(tenantRepository.findById(tenantId))
                .thenReturn(Optional.of(tenant));
        when(varianteProductoRepository.findByIdAndTenantId(eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(variante));

        StockSucursal stock = new StockSucursal();
        stock.setSucursal(sucursal);
        stock.setVarianteProducto(variante);
        stock.setStockFisico(20);
        stock.setStockReservado(0); // disponible = 20

        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(stock));
        when(pedidoRepository.countByTenantId(tenantId)).thenReturn(0L);
        when(pedidoRepository.existsByTenantIdAndNumeroPedido(eq(tenantId), anyString())).thenReturn(false);

        // El pedido persistido que se devuelve de save() y que se recuperará en obtenerPedidoPorId()
        Pedido pedidoGuardado = new Pedido();
        pedidoGuardado.setId(pedidoId);
        pedidoGuardado.setTenant(tenant);
        pedidoGuardado.setSucursal(sucursal);
        pedidoGuardado.setVendedor(usuario);
        pedidoGuardado.setNumeroPedido("PED-2026-001");
        pedidoGuardado.setTotal(new BigDecimal("300.00"));
        pedidoGuardado.setEstado("COMPLETADO");
        pedidoGuardado.setMetodoPago("EFECTIVO");

        when(pedidoRepository.save(any(Pedido.class))).thenReturn(pedidoGuardado);
        when(pedidoRepository.findByIdAndTenantId(eq(pedidoId), eq(tenantId)))
                .thenReturn(Optional.of(pedidoGuardado));
        when(pedidoDetalleRepository.findByPedidoIdWithRelations(pedidoId))
                .thenReturn(List.of());

        // ── Acción: crearPedido ────────────────────────────────────────────

        PedidoCreateRequest createRequest = new PedidoCreateRequest(
                1,
                null,
                "EFECTIVO",
                List.of(new PedidoItemRequest(varianteId, 3, new BigDecimal("100.00")))
        );

        pedidoService.crearPedido(tenantId, usuario, createRequest);

        // ── Verificación: registrarMovimiento con VENTA ────────────────────

        verify(kardexService).registrarMovimiento(
                eq(tenant),
                eq(sucursal),
                eq(variante),
                eq(usuario),
                eq("VENTA"),
                eq(3),          // cantidad vendida
                eq(20),         // stockAnterior
                eq(17),         // stockNuevo = 20 - 3
                eq("PED-2026-001"),
                contains("Venta en mostrador")
        );

        // ── Setup para cancelarPedido ──────────────────────────────────────

        // La variante ya está disponible; construimos el detalle del pedido a cancelar
        PedidoDetalle detalle = new PedidoDetalle();
        detalle.setId(1L);
        detalle.setPedido(pedidoGuardado);
        detalle.setVariante(variante);
        detalle.setCantidad(3);
        detalle.setPrecioUnitario(new BigDecimal("100.00"));
        detalle.setSubtotal(new BigDecimal("300.00"));

        StockSucursal stockParaCancelar = new StockSucursal();
        stockParaCancelar.setSucursal(sucursal);
        stockParaCancelar.setVarianteProducto(variante);
        stockParaCancelar.setStockFisico(17); // stock tras la venta

        when(pedidoDetalleRepository.findByPedidoIdWithRelations(eq(pedidoId)))
                .thenReturn(List.of(detalle));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(varianteId), eq(tenantId)))
                .thenReturn(Optional.of(stockParaCancelar));
        when(pagoRepository.findByPedidoId(pedidoId))
                .thenReturn(List.of());
        when(pedidoRepository.save(any(Pedido.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // ── Acción: cancelarPedido (estado COMPLETADO) ─────────────────────

        pedidoService.cancelarPedido(tenantId, pedidoId);

        // ── Verificación: registrarMovimiento con ANULACION_VENTA ─────────

        verify(kardexService).registrarMovimiento(
                eq(tenant),
                eq(sucursal),
                eq(variante),
                any(),              // vendedor (puede ser null o el usuario)
                eq("ANULACION_VENTA"),
                eq(3),              // cantidad revertida
                eq(17),             // stockAnterior (tras la venta)
                eq(20),             // stockNuevo = 17 + 3
                eq("PED-2026-001"),
                contains("Anulación de pedido")
        );

        // Verificar que el stock fue revertido correctamente
        assertThat(stockParaCancelar.getStockFisico())
                .as("El stock debe revertirse a 20 tras la anulación")
                .isEqualTo(20);
    }
}
