package com.saas.crm.service;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.TiendaTema;
import com.saas.crm.dto.tema.TiendaTemaResponse;
import com.saas.crm.dto.tema.TiendaTemaUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.TiendaTemaRepository;
import com.saas.crm.security.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TiendaTemaServiceTest {

    @Mock
    private TiendaTemaRepository tiendaTemaRepository;

    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private TiendaTemaService tiendaTemaService;

    private UUID tenantId;
    private Tenant tenant;
    private TiendaTema temaExistente;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Acme Corp");
        tenant.setSubdominio("acmecorp");

        temaExistente = TiendaTema.builder()
                .id(UUID.randomUUID())
                .tenant(tenant)
                .colorPrimario("#2563eb")
                .colorSecundario("#0f172a")
                .colorAcento("#38bdf8")
                .colorFondo("#f8fafc")
                .colorTexto("#0f172a")
                .heroColorInicio("#312e81")
                .heroColorFin("#020617")
                .fuenteTitulos("Inter")
                .fuenteTexto("Inter")
                .build();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void testObtenerTemaAdmin_Existente() {
        when(tiendaTemaRepository.findByTenantId(tenantId)).thenReturn(Optional.of(temaExistente));

        TiendaTemaResponse response = tiendaTemaService.obtenerTemaAdmin();

        assertNotNull(response);
        assertEquals("#2563eb", response.getColorPrimario());
        assertEquals("Inter", response.getFuenteTitulos());
    }

    @Test
    void testActualizarTemaAdmin_Valido() {
        when(tiendaTemaRepository.findByTenantId(tenantId)).thenReturn(Optional.of(temaExistente));
        when(tiendaTemaRepository.save(any(TiendaTema.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TiendaTemaUpdateRequest request = TiendaTemaUpdateRequest.builder()
                .colorPrimario("#ff0000")
                .colorSecundario("#111111")
                .colorAcento("#222222")
                .colorFondo("#ffffff")
                .colorTexto("#000000")
                .heroColorInicio("#aa0000")
                .heroColorFin("#330000")
                .fuenteTitulos("Roboto")
                .fuenteTexto("Open Sans")
                .logoUrl("http://example.com/logo.png")
                .build();

        TiendaTemaResponse response = tiendaTemaService.actualizarTemaAdmin(request);

        assertNotNull(response);
        assertEquals("#ff0000", response.getColorPrimario());
        assertEquals("Roboto", response.getFuenteTitulos());
        assertEquals("Open Sans", response.getFuenteTexto());
    }

    @Test
    void testActualizarTemaAdmin_ColorInvalido_LanzaExcepcion() {
        TiendaTemaUpdateRequest request = TiendaTemaUpdateRequest.builder()
                .colorPrimario("red") // Color no hex
                .colorSecundario("#111111")
                .colorAcento("#222222")
                .colorFondo("#ffffff")
                .colorTexto("#000000")
                .heroColorInicio("#aa0000")
                .heroColorFin("#330000")
                .fuenteTitulos("Roboto")
                .fuenteTexto("Open Sans")
                .build();

        assertThrows(BadRequestException.class, () -> tiendaTemaService.actualizarTemaAdmin(request));
    }

    @Test
    void testActualizarTemaAdmin_FuenteNoPermitida_LanzaExcepcion() {
        TiendaTemaUpdateRequest request = TiendaTemaUpdateRequest.builder()
                .colorPrimario("#ff0000")
                .colorSecundario("#111111")
                .colorAcento("#222222")
                .colorFondo("#ffffff")
                .colorTexto("#000000")
                .heroColorInicio("#aa0000")
                .heroColorFin("#330000")
                .fuenteTitulos("Comic Sans MS") // No en whitelist
                .fuenteTexto("Open Sans")
                .build();

        assertThrows(BadRequestException.class, () -> tiendaTemaService.actualizarTemaAdmin(request));
    }

    @Test
    void testSubirLogo_ValidoPNG() {
        when(tiendaTemaRepository.findByTenantId(tenantId)).thenReturn(Optional.of(temaExistente));
        when(tiendaTemaRepository.save(any(TiendaTema.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Magic bytes PNG: 89 50 4E 47 0D 0A 1A 0A
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x00};
        MockMultipartFile file = new MockMultipartFile("archivo", "logo.png", "image/png", pngHeader);

        var response = tiendaTemaService.subirLogo(file);

        assertNotNull(response);
        assertTrue(response.getUrl().contains("/uploads/" + tenantId + "/logo_"));
        assertTrue(response.getUrl().endsWith(".png"));
    }
}

