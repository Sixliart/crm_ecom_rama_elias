package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.ImportacionAuditoria;
import com.saas.crm.dto.importacion.ResultadoImportacionResponse;
import com.saas.crm.dto.importacion.ValidacionImportacionResponse;
import com.saas.crm.repository.ImportacionAuditoriaRepository;
import com.saas.crm.security.TenantContext;
import com.saas.crm.service.ImportacionMasivaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportacionControllerTest {

    @Mock
    private ImportacionMasivaService importacionMasivaService;

    @Mock
    private ImportacionAuditoriaRepository importacionAuditoriaRepository;

    @InjectMocks
    private ImportacionController importacionController;

    private UUID tenantId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);
        TenantContext.setUserRole("ROLE_ADMIN_EMPRESA");
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("GET /plantilla retorna archivo CSV con headers correctos")
    void descargarPlantilla_retornaCsv() {
        byte[] csvBytes = "entidad,ref\n".getBytes(StandardCharsets.UTF_8);
        when(importacionMasivaService.generarPlantillaCsv()).thenReturn(csvBytes);

        ResponseEntity<byte[]> response = importacionController.descargarPlantilla();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getFirst("Content-Disposition")).contains("plantilla-importacion.csv");
        assertThat(response.getBody()).isEqualTo(csvBytes);
    }

    @Test
    @DisplayName("POST /validar invoca el servicio en modo dry run")
    void validarCsv_invocaServicio() {
        MockMultipartFile file = new MockMultipartFile("archivo", "test.csv", "text/csv", new byte[]{});
        ValidacionImportacionResponse validacionResp = ValidacionImportacionResponse.builder()
                .valido(true)
                .totalFilas(10)
                .errores(Collections.emptyList())
                .build();

        when(importacionMasivaService.validarArchivoCsv(any())).thenReturn(validacionResp);

        ResponseEntity<ValidacionImportacionResponse> response = importacionController.validarCsv(file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isValido()).isTrue();
        verify(importacionMasivaService).validarArchivoCsv(file);
    }

    @Test
    @DisplayName("POST /ejecutar invoca la importación real con modo")
    void ejecutarImportacion_invocaServicio() {
        MockMultipartFile file = new MockMultipartFile("archivo", "test.csv", "text/csv", new byte[]{});
        ResultadoImportacionResponse resultadoResp = ResultadoImportacionResponse.builder()
                .exito(true)
                .mensaje("Importación exitosa")
                .totalProcesado(5)
                .resumenPorEntidad(Map.of("CATEGORIA", 2, "PRODUCTO", 3))
                .modo("AGREGAR")
                .build();

        when(importacionMasivaService.ejecutarImportacion(any(), eq("AGREGAR"))).thenReturn(resultadoResp);

        ResponseEntity<ResultadoImportacionResponse> response = importacionController.ejecutarImportacion(file, "AGREGAR");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isExito()).isTrue();
        verify(importacionMasivaService).ejecutarImportacion(file, "AGREGAR");
    }

    @Test
    @DisplayName("GET /historial retorna registros de auditoría del tenant")
    void obtenerHistorial_retornaLista() {
        ImportacionAuditoria aud = ImportacionAuditoria.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .nombreArchivo("test.csv")
                .modo("AGREGAR")
                .resultado("EXITOSA")
                .totalFilas(10)
                .build();

        when(importacionAuditoriaRepository.findByTenantIdOrderByFechaHoraDesc(tenantId)).thenReturn(List.of(aud));

        ResponseEntity<List<ImportacionAuditoria>> response = importacionController.obtenerHistorial();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
        verify(importacionAuditoriaRepository).findByTenantIdOrderByFechaHoraDesc(tenantId);
    }
}

