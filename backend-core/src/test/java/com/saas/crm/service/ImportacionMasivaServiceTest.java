package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.importacion.ValidacionImportacionResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import com.saas.crm.security.TenantContext;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportacionMasivaServiceTest {

    @Mock
    private EntityManager entityManager;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private CategoriaRepository categoriaRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private VarianteProductoRepository varianteProductoRepository;
    @Mock
    private StockSucursalRepository stockSucursalRepository;
    @Mock
    private SucursalRepository sucursalRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private RolRepository rolRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private PedidoDetalleRepository pedidoDetalleRepository;
    @Mock
    private PagoRepository pagoRepository;
    @Mock
    private ImportacionAuditoriaRepository importacionAuditoriaRepository;
    @Mock
    private AuditoriaService auditoriaService;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ImportacionMasivaService importacionMasivaService;

    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
        TenantContext.setUserId(UUID.randomUUID());
        TenantContext.setUserRole("ROLE_ADMIN_EMPRESA");

        lenient().when(varianteProductoRepository.findBySkuAndTenantId(any(), any())).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Generar plantilla CSV produce contenido no vacío con encabezados correctos")
    void generarPlantillaCsv_exitoso() {
        byte[] plantillaBytes = importacionMasivaService.generarPlantillaCsv();
        assertThat(plantillaBytes).isNotNull();
        String csvContent = new String(plantillaBytes, StandardCharsets.UTF_8);
        assertThat(csvContent).contains("entidad,ref,ref_padre,ref_categoria");
        assertThat(csvContent).contains("CATEGORIA");
        assertThat(csvContent).contains("PRODUCTO");
        assertThat(csvContent).contains("CLIENTE");
        assertThat(csvContent).contains("VENTA");
    }

    @Test
    @DisplayName("Validación (Dry Run) exitosa cuando el CSV es completamente coherente")
    void validarArchivoCsv_exitoso() {
        String csv = """
                entidad,ref,ref_padre,ref_categoria,ref_cliente,ref_vendedor,ref_venta,ref_producto,nombre,descripcion,sku,precio,costo,stock,ci_nit,email,telefono,cargo,salario,fecha,numero_pedido,total,monto,estado,metodo_pago,canal_origen,cantidad,precio_unitario,subtotal,activo
                CATEGORIA,CAT-1,,,,,,,Bebidas,Gaseosas y jugos,,,,,,,,,,,,,,,,,,,,true
                CATEGORIA,CAT-2,CAT-1,,,,,,Gaseosas,Gaseosas con gas,,,,,,,,,,,,,,,,,,,,true
                PRODUCTO,PROD-1,,CAT-2,,,,,Coca Cola 2L,Botella descartable,SKU-CC-2L,12.50,8.00,100,,,,,,,,,,,,,,,,true
                CLIENTE,CLI-1,,,,,,,"Juan Pérez",,,,,,1234567,juan.perez@test.com,+59170011223,,,"1995-04-10",,,,,,,,,true
                VENDEDOR,VEN-1,,,,,,,"Laura Gómez",,,,,,,laura@empresa.com,+59170022334,Vendedora,3000.00,,,,,,,,,,true
                VENTA,VTA-1,,,CLI-1,VEN-1,,,,,,,,,,,"2026-11-15 12:00:00",PED-001,25.00,,COMPLETADO,EFECTIVO,POS,,,,true
                DETALLE_VENTA,DET-1,,,,,VTA-1,PROD-1,,,SKU-CC-2L,,8.00,,,,,,,,,,,,,2,12.50,25.00,true
                REEMBOLSO,REM-1,,,,,VTA-1,,,,,,,,,,,"2026-11-15 14:00:00",,,12.50,REEMBOLSADO,EFECTIVO,,,,true
                """;

        MockMultipartFile file = new MockMultipartFile(
                "archivo", "importacion.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        ValidacionImportacionResponse resp = importacionMasivaService.validarArchivoCsv(file);
        if (!resp.isValido()) {
            System.out.println("DEBUG ERRORES: " + resp.getErrores());
        }

        assertThat(resp.isValido()).isTrue();
        assertThat(resp.getErrores()).isEmpty();
        assertThat(resp.getTotalFilas()).isEqualTo(8);
        assertThat(resp.getFilasPorEntidad().get("CATEGORIA")).isEqualTo(2);
        assertThat(resp.getFilasPorEntidad().get("PRODUCTO")).isEqualTo(1);
        assertThat(resp.getFilasPorEntidad().get("CLIENTE")).isEqualTo(1);
        assertThat(resp.getFilasPorEntidad().get("VENDEDOR")).isEqualTo(1);
        assertThat(resp.getFilasPorEntidad().get("VENTA")).isEqualTo(1);
        assertThat(resp.getFilasPorEntidad().get("DETALLE_VENTA")).isEqualTo(1);
        assertThat(resp.getFilasPorEntidad().get("REEMBOLSO")).isEqualTo(1);
    }

    @Test
    @DisplayName("Validación (Dry Run) detecta errores con número de fila y motivo")
    void validarArchivoCsv_conErrores() {
        String csv = """
                entidad,ref,ref_padre,ref_categoria,ref_cliente,ref_vendedor,ref_venta,ref_producto,nombre,descripcion,sku,precio,costo,stock,ci_nit,email,telefono,cargo,salario,fecha,numero_pedido,total,monto,estado,metodo_pago,canal_origen,cantidad,precio_unitario,subtotal,activo
                CATEGORIA,,,,,"","","",,,,,,,,,,,,,,,,,,,,,true
                PRODUCTO,PROD-1,,CAT-INEXISTENTE,,"","","",Producto Test,,SKU-1,-5.00,-1.00,-10,,,,,,,,,,,,,,,,true
                CLIENTE,CLI-1,,,,"","","","Cliente Uno",,,"",,"",1234567,email-invalido,+59170011223,,,,,,,,,,,true
                VENTA,VTA-1,,,CLI-INEXISTENTE,,"","",,,,,,,,,,"2026-11-15",PED-001,10.00,,COMPLETADO,EFECTIVO,POS,,,,true
                """;

        MockMultipartFile file = new MockMultipartFile(
                "archivo", "test_errores.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        ValidacionImportacionResponse resp = importacionMasivaService.validarArchivoCsv(file);

        assertThat(resp.isValido()).isFalse();
        assertThat(resp.getErrores()).isNotEmpty();

        // Verificar que hay errores detectados en las filas respectivas
        boolean tieneErrorFila2 = resp.getErrores().stream().anyMatch(e -> e.getFila() == 2);
        boolean tieneErrorPrecioNegativo = resp.getErrores().stream().anyMatch(e -> e.getCampo().equals("precio"));
        boolean tieneErrorEmailInvalido = resp.getErrores().stream().anyMatch(e -> e.getCampo().equals("email"));
        boolean tieneErrorCatInexistente = resp.getErrores().stream().anyMatch(e -> e.getCampo().equals("ref_categoria"));
        boolean tieneErrorCliInexistente = resp.getErrores().stream().anyMatch(e -> e.getCampo().equals("ref_cliente"));

        assertThat(tieneErrorFila2).isTrue();
        assertThat(tieneErrorPrecioNegativo).isTrue();
        assertThat(tieneErrorEmailInvalido).isTrue();
        assertThat(tieneErrorCatInexistente).isTrue();
        assertThat(tieneErrorCliInexistente).isTrue();
    }

    @Test
    @DisplayName("Columna tenant en CSV es ignorada y no interfiere con la validación")
    void validarArchivoCsv_ignoraColumnaTenant() {
        String csv = """
                tenant,entidad,ref,ref_padre,ref_categoria,ref_cliente,ref_vendedor,ref_venta,ref_producto,nombre,descripcion,sku,precio,costo,stock,ci_nit,email,telefono,cargo,salario,fecha,numero_pedido,total,monto,estado,metodo_pago,canal_origen,cantidad,precio_unitario,subtotal,activo
                HACK_TENANT_ID,CATEGORIA,CAT-1,,,,"","","",Lácteos,Productos lácteos,,,,,,,,,,,,,,,,,,,,true
                """;

        MockMultipartFile file = new MockMultipartFile(
                "archivo", "con_tenant.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)
        );

        ValidacionImportacionResponse resp = importacionMasivaService.validarArchivoCsv(file);
        if (!resp.isValido()) {
            System.out.println("DEBUG ERRORES: " + resp.getErrores());
        }

        assertThat(resp.isValido()).isTrue();
        assertThat(resp.getErrores()).isEmpty();
        assertThat(resp.getFilasPorEntidad().get("CATEGORIA")).isEqualTo(1);
    }

    @Test
    @DisplayName("Archivo que no es CSV lanza BadRequestException")
    void validarArchivoCsv_extensionInvalida() {
        MockMultipartFile file = new MockMultipartFile(
                "archivo", "datos.xlsx", "application/vnd.ms-excel", new byte[]{1, 2, 3}
        );

        assertThatThrownBy(() -> importacionMasivaService.validarArchivoCsv(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(".csv");
    }

    @Test
    @DisplayName("Sin tenant en sesión lanza BadRequestException")
    void sinTenantEnContexto_lanzaError() {
        TenantContext.clear();

        MockMultipartFile file = new MockMultipartFile(
                "archivo", "datos.csv", "text/csv", "entidad,ref\n".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> importacionMasivaService.validarArchivoCsv(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Tenant");
    }
}
