package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.inventario.MovimientoInventarioResponse;
import com.saas.crm.dto.inventario.TransferenciaItemRequest;
import com.saas.crm.dto.inventario.TransferenciaLoteRequest;
import com.saas.crm.dto.inventario.TransferenciaStockRequest;
import com.saas.crm.dto.inventario.TransferenciaStockResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KardexServiceTest {

    @Mock
    private MovimientoInventarioRepository movimientoInventarioRepository;
    @Mock
    private StockSucursalRepository stockSucursalRepository;
    @Mock
    private SucursalRepository sucursalRepository;
    @Mock
    private VarianteProductoRepository varianteProductoRepository;
    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private KardexService kardexService;

    private UUID tenantId;
    private Tenant tenant;
    private Usuario usuario;
    private Sucursal sucursalOrigen;
    private Sucursal sucursalDestino;
    private Producto producto;
    private VarianteProducto variante;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Kardex Test");

        usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setNombreCompleto("Operador Almacén");
        usuario.setEmail("almacen@test.com");
        usuario.setTenant(tenant);

        sucursalOrigen = new Sucursal();
        sucursalOrigen.setId(1);
        sucursalOrigen.setTenant(tenant);
        sucursalOrigen.setNombre("Almacén Central");
        sucursalOrigen.setActivo(true);

        sucursalDestino = new Sucursal();
        sucursalDestino.setId(2);
        sucursalDestino.setTenant(tenant);
        sucursalDestino.setNombre("Sucursal Norte");
        sucursalDestino.setActivo(true);

        producto = new Producto();
        producto.setId(UUID.randomUUID());
        producto.setTenant(tenant);
        producto.setNombre("Laptop Pro");
        producto.setActivo(true);

        variante = new VarianteProducto();
        variante.setId(UUID.randomUUID());
        variante.setTenant(tenant);
        variante.setProducto(producto);
        variante.setSku("LAP-PRO-16");
        variante.setNombreVariante("16GB RAM / 512GB SSD");
        variante.setPrecio(new BigDecimal("1200.00"));
        variante.setActivo(true);
    }

    @Test
    @DisplayName("transferirStock: exitoso entre dos sucursales con ordenamiento anti-deadlock de locks")
    void transferirStock_exitoso() {
        // Simular que origen es id 2 y destino es id 1 (para probar ordenamiento: lockea 1 primero, luego 2)
        sucursalOrigen.setId(2);
        sucursalDestino.setId(1);

        TransferenciaStockRequest request = new TransferenciaStockRequest(
                2, 1, variante.getId(), 5, "Reabastecimiento urgente"
        );

        when(sucursalRepository.findByIdAndTenantId(eq(2), eq(tenantId))).thenReturn(Optional.of(sucursalOrigen));
        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId))).thenReturn(Optional.of(sucursalDestino));
        when(varianteProductoRepository.findByIdAndTenantId(eq(variante.getId()), eq(tenantId))).thenReturn(Optional.of(variante));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        StockSucursal stockOrigen = new StockSucursal();
        stockOrigen.setId(10L);
        stockOrigen.setTenant(tenant);
        stockOrigen.setSucursal(sucursalOrigen);
        stockOrigen.setVarianteProducto(variante);
        stockOrigen.setStockFisico(12);
        stockOrigen.setStockReservado(2); // Disponible = 12 - 2 = 10

        StockSucursal stockDestino = new StockSucursal();
        stockDestino.setId(20L);
        stockDestino.setTenant(tenant);
        stockDestino.setSucursal(sucursalDestino);
        stockDestino.setVarianteProducto(variante);
        stockDestino.setStockFisico(3);
        stockDestino.setStockReservado(0);

        // idMenor = 1 (destino), idMayor = 2 (origen)
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockDestino));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(2), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockOrigen));

        when(movimientoInventarioRepository.save(any(MovimientoInventario.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TransferenciaStockResponse response = kardexService.transferirStock(tenantId, usuario, request);

        assertThat(response).isNotNull();
        assertThat(response.referenciaDocumento()).startsWith("TRASP-");
        assertThat(response.mensaje()).contains("exitosamente");

        // Verificar orden de adquisición de locks pesimistas (1 primero, luego 2)
        InOrder inOrderLocks = inOrder(stockSucursalRepository);
        inOrderLocks.verify(stockSucursalRepository).findBySucursalAndVarianteForUpdate(1, variante.getId(), tenantId);
        inOrderLocks.verify(stockSucursalRepository).findBySucursalAndVarianteForUpdate(2, variante.getId(), tenantId);

        // Verificar stocks actualizados
        assertThat(stockOrigen.getStockFisico()).isEqualTo(7); // 12 - 5
        assertThat(stockDestino.getStockFisico()).isEqualTo(8); // 3 + 5
        verify(stockSucursalRepository).save(stockOrigen);
        verify(stockSucursalRepository).save(stockDestino);

        // Verificar 2 movimientos en kardex
        verify(movimientoInventarioRepository, times(2)).save(any(MovimientoInventario.class));
        assertThat(response.salida().tipoMovimiento()).isEqualTo("TRANSFERENCIA_SALIDA");
        assertThat(response.salida().cantidad()).isEqualTo(5);
        assertThat(response.salida().stockAnterior()).isEqualTo(12);
        assertThat(response.salida().stockNuevo()).isEqualTo(7);

        assertThat(response.entrada().tipoMovimiento()).isEqualTo("TRANSFERENCIA_ENTRADA");
        assertThat(response.entrada().cantidad()).isEqualTo(5);
        assertThat(response.entrada().stockAnterior()).isEqualTo(3);
        assertThat(response.entrada().stockNuevo()).isEqualTo(8);
    }

    @Test
    @DisplayName("transferirStock: exitoso con múltiples ítems en lote y consolidación de variantes repetidas")
    void transferirStock_multiplesItems_exitoso() {
        VarianteProducto variante2 = new VarianteProducto();
        variante2.setId(UUID.randomUUID());
        variante2.setTenant(tenant);
        variante2.setProducto(producto);
        variante2.setSku("LAP-PRO-32");
        variante2.setNombreVariante("32GB RAM / 1TB SSD");
        variante2.setActivo(true);

        // Lote con variante 1 repetida (2 + 3 = 5 un.) y variante 2 (4 un.)
        TransferenciaLoteRequest request = new TransferenciaLoteRequest(
                1, 2, "Traspaso múltiple",
                List.of(
                        new TransferenciaItemRequest(variante.getId(), 2),
                        new TransferenciaItemRequest(variante2.getId(), 4),
                        new TransferenciaItemRequest(variante.getId(), 3)
                )
        );

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId))).thenReturn(Optional.of(sucursalOrigen));
        when(sucursalRepository.findByIdAndTenantId(eq(2), eq(tenantId))).thenReturn(Optional.of(sucursalDestino));
        when(varianteProductoRepository.findByIdAndTenantId(eq(variante.getId()), eq(tenantId))).thenReturn(Optional.of(variante));
        when(varianteProductoRepository.findByIdAndTenantId(eq(variante2.getId()), eq(tenantId))).thenReturn(Optional.of(variante2));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        StockSucursal stockOrigen1 = new StockSucursal();
        stockOrigen1.setStockFisico(10);
        stockOrigen1.setStockReservado(0);

        StockSucursal stockDestino1 = new StockSucursal();
        stockDestino1.setStockFisico(2);
        stockDestino1.setStockReservado(0);

        StockSucursal stockOrigen2 = new StockSucursal();
        stockOrigen2.setStockFisico(8);
        stockOrigen2.setStockReservado(1); // disp = 7 >= 4

        StockSucursal stockDestino2 = new StockSucursal();
        stockDestino2.setStockFisico(0);
        stockDestino2.setStockReservado(0);

        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockOrigen1));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(2), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockDestino1));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(variante2.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockOrigen2));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(2), eq(variante2.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockDestino2));

        when(movimientoInventarioRepository.save(any(MovimientoInventario.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TransferenciaStockResponse response = kardexService.transferirStock(tenantId, usuario, request);

        assertThat(response).isNotNull();
        assertThat(response.referenciaDocumento()).startsWith("TRASP-");
        assertThat(response.movimientos()).hasSize(4); // 2 salidas + 2 entradas

        // Verificar stocks de variante 1 (descontó 5)
        assertThat(stockOrigen1.getStockFisico()).isEqualTo(5); // 10 - 5
        assertThat(stockDestino1.getStockFisico()).isEqualTo(7); // 2 + 5

        // Verificar stocks de variante 2 (descontó 4)
        assertThat(stockOrigen2.getStockFisico()).isEqualTo(4); // 8 - 4
        assertThat(stockDestino2.getStockFisico()).isEqualTo(4); // 0 + 4

        verify(movimientoInventarioRepository, times(4)).save(any(MovimientoInventario.class));
    }

    @Test
    @DisplayName("transferirStock: lanza 400 Bad Request si origen y destino son iguales")
    void transferirStock_mismoOrigenYDestino_lanza400() {
        TransferenciaStockRequest request = new TransferenciaStockRequest(
                1, 1, variante.getId(), 5, "Traspaso inválido"
        );

        assertThatThrownBy(() -> kardexService.transferirStock(tenantId, usuario, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("deben ser diferentes");
    }

    @Test
    @DisplayName("transferirStock: lanza 400 Bad Request si la sucursal de origen está inactiva")
    void transferirStock_sucursalInactiva_lanza400() {
        sucursalOrigen.setActivo(false);
        TransferenciaStockRequest request = new TransferenciaStockRequest(
                1, 2, variante.getId(), 5, "Traspaso"
        );

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId))).thenReturn(Optional.of(sucursalOrigen));

        assertThatThrownBy(() -> kardexService.transferirStock(tenantId, usuario, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactiva");
    }

    @Test
    @DisplayName("transferirStock: lanza 400 Bad Request si el stock disponible en origen es insuficiente")
    void transferirStock_stockInsuficiente_lanza400() {
        TransferenciaStockRequest request = new TransferenciaStockRequest(
                1, 2, variante.getId(), 10, "Traspaso excesivo"
        );

        when(sucursalRepository.findByIdAndTenantId(eq(1), eq(tenantId))).thenReturn(Optional.of(sucursalOrigen));
        when(sucursalRepository.findByIdAndTenantId(eq(2), eq(tenantId))).thenReturn(Optional.of(sucursalDestino));
        when(varianteProductoRepository.findByIdAndTenantId(eq(variante.getId()), eq(tenantId))).thenReturn(Optional.of(variante));
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        StockSucursal stockOrigen = new StockSucursal();
        stockOrigen.setStockFisico(6);
        stockOrigen.setStockReservado(2); // Disponible = 4 < 10

        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(1), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.of(stockOrigen));
        when(stockSucursalRepository.findBySucursalAndVarianteForUpdate(eq(2), eq(variante.getId()), eq(tenantId)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> kardexService.transferirStock(tenantId, usuario, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Stock insuficiente en origen");
    }

    @Test
    @DisplayName("registrarMovimiento: persiste correctamente un registro en el Kardex")
    void registrarMovimiento_exitoso() {
        when(movimientoInventarioRepository.save(any(MovimientoInventario.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        MovimientoInventario mov = MovimientoInventario.builder()
                .tenant(tenant)
                .sucursal(sucursalOrigen)
                .varianteProducto(variante)
                .usuario(usuario)
                .tipoMovimiento("ENTRADA_MANUAL")
                .cantidad(15)
                .stockAnterior(0)
                .stockNuevo(15)
                .referenciaDocumento("AJUSTE-MANUAL")
                .motivo("Inventario inicial")
                .build();

        MovimientoInventario res = kardexService.registrarMovimiento(
                tenant,
                sucursalOrigen,
                variante,
                usuario,
                "ENTRADA_MANUAL",
                15,
                0,
                15,
                "AJUSTE-MANUAL",
                "Inventario inicial"
        );

        assertThat(res).isNotNull();
        assertThat(res.getTipoMovimiento()).isEqualTo("ENTRADA_MANUAL");
        assertThat(res.getCantidad()).isEqualTo(15);
        assertThat(res.getStockAnterior()).isEqualTo(0);
        assertThat(res.getStockNuevo()).isEqualTo(15);
        assertThat(res.getReferenciaDocumento()).isEqualTo("AJUSTE-MANUAL");
        assertThat(res.getUsuario()).isEqualTo(usuario);
        verify(movimientoInventarioRepository).save(any(MovimientoInventario.class));
    }

    @Test
    @DisplayName("listarMovimientos: consulta paginada y mapeo a DTO")
    void listarMovimientos_exitoso() {
        MovimientoInventario mov = MovimientoInventario.builder()
                .id(UUID.randomUUID())
                .tenant(tenant)
                .sucursal(sucursalOrigen)
                .varianteProducto(variante)
                .usuario(usuario)
                .tipoMovimiento("VENTA")
                .cantidad(2)
                .stockAnterior(10)
                .stockNuevo(8)
                .referenciaDocumento("PED-2026-0001")
                .motivo("Venta mostrador")
                .createdAt(LocalDateTime.now())
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(movimientoInventarioRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mov), pageable, 1));

        Page<MovimientoInventarioResponse> pagina = kardexService.listarMovimientos(
                tenantId, 1, variante.getId(), "VENTA", pageable
        );

        assertThat(pagina).isNotNull();
        assertThat(pagina.getTotalElements()).isEqualTo(1);
        MovimientoInventarioResponse dto = pagina.getContent().getFirst();
        assertThat(dto.sucursalNombre()).isEqualTo("Almacén Central");
        assertThat(dto.productoNombre()).isEqualTo("Laptop Pro");
        assertThat(dto.sku()).isEqualTo("LAP-PRO-16");
        assertThat(dto.cantidad()).isEqualTo(2);
        assertThat(dto.referenciaDocumento()).isEqualTo("PED-2026-0001");
    }
}

