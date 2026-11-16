package com.saas.crm.service;

import com.saas.crm.dto.tema.ImagenUploadResponse;
import com.saas.crm.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceImagenTest {

    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private VarianteProductoRepository varianteProductoRepository;
    @Mock
    private StockSucursalRepository stockSucursalRepository;
    @Mock
    private CategoriaRepository categoriaRepository;
    @Mock
    private SucursalRepository sucursalRepository;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private KardexService kardexService;

    @InjectMocks
    private CatalogoService catalogoService;

    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Debe subir exitosamente una imagen PNG válida")
    void subirImagenPngValida() throws IOException {
        // Cabecera PNG: 89 50 4E 47 0D 0A 1A 0A
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "archivo",
                "producto.png",
                "image/png",
                pngBytes
        );

        ImagenUploadResponse response = catalogoService.subirImagenProducto(tenantId, file);

        assertThat(response).isNotNull();
        assertThat(response.getUrl()).startsWith("/uploads/" + tenantId + "/prod_");
        assertThat(response.getUrl()).endsWith(".png");

        // Limpiar archivo creado en disco de prueba
        limpiarDirectorioPrueba(tenantId);
    }

    @Test
    @DisplayName("Debe subir exitosamente una imagen JPG válida")
    void subirImagenJpgValida() throws IOException {
        // Cabecera JPEG: FF D8 FF
        byte[] jpgBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        MockMultipartFile file = new MockMultipartFile(
                "archivo",
                "foto.jpg",
                "image/jpeg",
                jpgBytes
        );

        ImagenUploadResponse response = catalogoService.subirImagenProducto(tenantId, file);

        assertThat(response).isNotNull();
        assertThat(response.getUrl()).startsWith("/uploads/" + tenantId + "/prod_");
        assertThat(response.getUrl()).endsWith(".jpg");

        limpiarDirectorioPrueba(tenantId);
    }

    @Test
    @DisplayName("Debe rechazar archivos con extensiones no permitidas (ej. .pdf, .webp, .gif)")
    void rechazarExtensionInvalida() {
        MockMultipartFile file = new MockMultipartFile(
                "archivo",
                "documento.pdf",
                "application/pdf",
                new byte[]{0x25, 0x50, 0x44, 0x46}
        );

        assertThatThrownBy(() -> catalogoService.subirImagenProducto(tenantId, file))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Solo se aceptan imágenes PNG, JPG y JPEG");
    }

    @Test
    @DisplayName("Debe rechazar archivo con extensión png pero contenido no-imagen")
    void rechazarContenidoFalso() {
        MockMultipartFile file = new MockMultipartFile(
                "archivo",
                "malicioso.png",
                "image/png",
                "este no es un png real".getBytes()
        );

        assertThatThrownBy(() -> catalogoService.subirImagenProducto(tenantId, file))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no es una imagen válida en formato PNG, JPG o JPEG");
    }

    @Test
    @DisplayName("Debe rechazar archivo vacío")
    void rechazarArchivoVacio() {
        MockMultipartFile file = new MockMultipartFile(
                "archivo",
                "vacio.jpg",
                "image/jpeg",
                new byte[0]
        );

        assertThatThrownBy(() -> catalogoService.subirImagenProducto(tenantId, file))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("obligatorio");
    }

    private void limpiarDirectorioPrueba(UUID tid) {
        Path dir = Paths.get("uploads", tid.toString());
        if (Files.exists(dir)) {
            try {
                Files.walk(dir)
                        .sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            } catch (Exception ignored) {
            }
        }
    }
}
