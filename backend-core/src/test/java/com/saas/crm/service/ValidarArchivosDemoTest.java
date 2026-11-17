package com.saas.crm.service;

import com.saas.crm.dto.importacion.ValidacionImportacionResponse;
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

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ValidarArchivosDemoTest {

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
        lenient().when(usuarioRepository.existsByEmail(any())).thenReturn(false);
        lenient().when(categoriaRepository.countByTenantId(any())).thenReturn(0L);
        lenient().when(productoRepository.countByTenantId(any())).thenReturn(0L);
        lenient().when(clienteRepository.countByTenantId(any())).thenReturn(0L);
        lenient().when(pedidoRepository.countByTenantId(any())).thenReturn(0L);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private void validarArchivoCsv(String filename) throws Exception {
        Path path = Paths.get("..", "demo-data", filename);
        File file = path.toFile();
        if (!file.exists()) {
            path = Paths.get("demo-data", filename);
            file = path.toFile();
        }
        assertThat(file.exists()).withFailMessage("El archivo " + filename + " no existe en: " + file.getAbsolutePath()).isTrue();

        byte[] content;
        try (FileInputStream fis = new FileInputStream(file)) {
            content = fis.readAllBytes();
        }

        MockMultipartFile multipartFile = new MockMultipartFile(
                "archivo",
                filename,
                "text/csv",
                content
        );

        ValidacionImportacionResponse resp = importacionMasivaService.validarArchivoCsv(multipartFile);

        if (!resp.isValido()) {
            System.err.println("=== ERRORES EN " + filename + " ===");
            resp.getErrores().forEach(e ->
                    System.err.println("Fila " + e.getFila() + " [" + e.getEntidad() + "." + e.getCampo() + "]: " + e.getMotivo())
            );
        }

        assertThat(resp.isValido())
                .withFailMessage("El archivo " + filename + " falló la validación con " + resp.getErrores().size() + " errores.")
                .isTrue();
        assertThat(resp.getErrores()).isEmpty();

        System.out.println(">>> Validación EXITOSA para: " + filename);
        System.out.println("    Total filas procesadas: " + resp.getTotalFilas());
        System.out.println("    Resumen por entidad: " + resp.getFilasPorEntidad());
    }

    @Test
    @DisplayName("Validar tienda_electrodomesticos.csv sin errores")
    void validarTiendaElectrodomesticos() throws Exception {
        validarArchivoCsv("tienda_electrodomesticos.csv");
    }

    @Test
    @DisplayName("Validar tienda_ropa.csv sin errores")
    void validarTiendaRopa() throws Exception {
        validarArchivoCsv("tienda_ropa.csv");
    }

    @Test
    @DisplayName("Validar tienda_zapatos.csv sin errores")
    void validarTiendaZapatos() throws Exception {
        validarArchivoCsv("tienda_zapatos.csv");
    }
}
