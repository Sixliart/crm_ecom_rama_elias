package com.saas.crm.controller.admin;

import com.saas.crm.dto.demo.DemoDataResponse;
import com.saas.crm.service.demo.DemoDataGeneratorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemoDataControllerTest {

    @Mock
    private DemoDataGeneratorService demoDataGeneratorService;

    @InjectMocks
    private DemoDataController demoDataController;

    @Test
    @DisplayName("Debe invocar generación de 5000 pedidos demo")
    void testGenerarDatosDemo() {
        DemoDataResponse mockResponse = new DemoDataResponse(
                5000, 12500, 750, 1200, 1850L, "Éxito"
        );

        when(demoDataGeneratorService.generarDatosDemo(5000)).thenReturn(mockResponse);

        ResponseEntity<DemoDataResponse> response = demoDataController.generarDatosDemo(5000);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().pedidosGenerados()).isEqualTo(5000);
        assertThat(response.getBody().detallesGenerados()).isEqualTo(12500);
        verify(demoDataGeneratorService).generarDatosDemo(5000);
    }

    @Test
    @DisplayName("Debe invocar limpieza de datos demo")
    void testLimpiarDatosDemo() {
        Map<String, Object> mockResponse = Map.of(
                "pedidosEliminados", 5000,
                "mensaje", "Datos demo eliminados exitosamente"
        );

        when(demoDataGeneratorService.limpiarDatosDemo()).thenReturn(mockResponse);

        ResponseEntity<Map<String, Object>> response = demoDataController.limpiarDatosDemo();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("pedidosEliminados")).isEqualTo(5000);
        verify(demoDataGeneratorService).limpiarDatosDemo();
    }
}

