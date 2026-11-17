package com.saas.crm.controller.admin;

import com.saas.crm.controller.dashboard.DashboardController;
import com.saas.crm.domain.enums.Widget;
import com.saas.crm.dto.dashboard.DashboardConfigItemDTO;
import com.saas.crm.dto.dashboard.DashboardWidgetResponseDTO;
import com.saas.crm.service.dashboard.DashboardService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock
    private DashboardService dashboardService;

    @InjectMocks
    private DashboardController controller;

    @Test
    @DisplayName("Debe consultar datos de un widget con parámetros de fecha")
    void testObtenerWidget() {
        LocalDate desde = LocalDate.of(2026, 11, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 15);

        DashboardWidgetResponseDTO mockResponse = DashboardWidgetResponseDTO.builder()
                .widget(Widget.BALANCE_DEL_MES.name())
                .codigo(Widget.BALANCE_DEL_MES.getCodigo())
                .titulo("Balance del Mes")
                .tipoVisual("kpi")
                .datos(Map.of("totalVentas", 15000.0))
                .metadata(Map.of("esVendedor", false))
                .build();

        when(dashboardService.obtenerDatosWidget(eq("BALANCE_DEL_MES"), eq(desde), eq(hasta)))
                .thenReturn(mockResponse);

        ResponseEntity<DashboardWidgetResponseDTO> response = controller.obtenerWidget("BALANCE_DEL_MES", desde, hasta);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getWidget()).isEqualTo("BALANCE_DEL_MES");
        assertThat(response.getBody().getTitulo()).isEqualTo("Balance del Mes");
        verify(dashboardService).obtenerDatosWidget(eq("BALANCE_DEL_MES"), eq(desde), eq(hasta));
    }

    @Test
    @DisplayName("Debe obtener la configuración ordenada de widgets del usuario")
    void testObtenerConfiguracion() {
        List<DashboardConfigItemDTO> mockConfig = List.of(
                DashboardConfigItemDTO.builder().widget("BALANCE_DEL_MES").orden(0).activo(true).build(),
                DashboardConfigItemDTO.builder().widget("VENTAS_HOY_VS_AYER").orden(1).activo(true).build()
        );

        when(dashboardService.obtenerConfiguracionUsuario()).thenReturn(mockConfig);

        ResponseEntity<List<DashboardConfigItemDTO>> response = controller.obtenerConfiguracion();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(2);
        assertThat(response.getBody().get(0).getWidget()).isEqualTo("BALANCE_DEL_MES");
    }

    @Test
    @DisplayName("Debe guardar la nueva configuración de orden y visibilidad de widgets")
    void testGuardarConfiguracion() {
        List<DashboardConfigItemDTO> items = List.of(
                DashboardConfigItemDTO.builder().widget("TOP_PRODUCTOS").orden(0).activo(true).build()
        );

        when(dashboardService.guardarConfiguracionUsuario(any())).thenReturn(items);

        ResponseEntity<List<DashboardConfigItemDTO>> response = controller.guardarConfiguracion(items);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
        verify(dashboardService).guardarConfiguracionUsuario(items);
    }

    @Test
    @DisplayName("Debe listar el catálogo de widgets disponibles")
    void testListarWidgets() {
        List<DashboardConfigItemDTO> mockCatalogo = List.of(
                DashboardConfigItemDTO.builder().widget("BALANCE_DEL_MES").permitido(true).build()
        );

        when(dashboardService.listarCatalogoWidgets()).thenReturn(mockCatalogo);

        ResponseEntity<List<DashboardConfigItemDTO>> response = controller.listarWidgets();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(1);
    }
}

