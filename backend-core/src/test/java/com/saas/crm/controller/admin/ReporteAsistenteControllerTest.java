package com.saas.crm.controller.admin;

import com.saas.crm.domain.enums.TipoReporte;
import com.saas.crm.dto.reporte.asistente.ReporteConsultaParametros;
import com.saas.crm.dto.reporte.asistente.ReporteRespuestaDTO;
import com.saas.crm.dto.reporte.asistente.ReporteTextoRequest;
import com.saas.crm.service.reporte.ReporteAiParserService;
import com.saas.crm.service.reporte.ReporteExportService;
import com.saas.crm.service.reporte.ReporteQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteAsistenteControllerTest {

    @Mock
    private ReporteAiParserService reporteAiParserService;

    @Mock
    private ReporteQueryService reporteQueryService;

    @Mock
    private ReporteExportService reporteExportService;

    @InjectMocks
    private ReporteAsistenteController controller;

    @Test
    @DisplayName("Debe consultar reporte por texto interpretando con Gemini y ejecutando query fija")
    void testConsultarReportePorTexto() {
        ReporteTextoRequest request = new ReporteTextoRequest("Ventas de los últimos 30 días");
        ReporteConsultaParametros params = new ReporteConsultaParametros(
                TipoReporte.VENTAS_POR_FECHA,
                LocalDate.now().minusDays(30),
                LocalDate.now(),
                null
        );
        ReporteRespuestaDTO mockRespuesta = new ReporteRespuestaDTO(
                "Evolución de Ventas",
                List.of("Fecha", "Cantidad de Pedidos", "Total Facturado"),
                List.of(List.of("2026-11-01", "5", "Bs. 1,250.00")),
                params
        );

        when(reporteAiParserService.interpretarConsulta(request.texto())).thenReturn(params);
        when(reporteQueryService.ejecutarReporte(params)).thenReturn(mockRespuesta);
        when(reporteAiParserService.sintetizarConclusion(eq(request.texto()), eq("Evolución de Ventas"), any(), any()))
                .thenReturn("Análisis ejecutivo del periodo comercial.");

        ResponseEntity<ReporteRespuestaDTO> response = controller.consultarReporte(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().titulo()).isEqualTo("Evolución de Ventas");
        assertThat(response.getBody().columnas()).containsExactly("Fecha", "Cantidad de Pedidos", "Total Facturado");
        assertThat(response.getBody().filas()).hasSize(1);
        verify(reporteAiParserService).interpretarConsulta(request.texto());
        verify(reporteQueryService).ejecutarReporte(params);
    }

    @Test
    @DisplayName("Debe exportar reporte a Excel XLSX con cabecera attachment correcta")
    void testExportarExcel() {
        ReporteConsultaParametros params = new ReporteConsultaParametros(
                TipoReporte.TOP_PRODUCTOS,
                LocalDate.now().minusDays(7),
                LocalDate.now(),
                5
        );
        byte[] fakeExcelBytes = new byte[]{1, 2, 3, 4, 5};

        when(reporteExportService.exportarReporte(params, "xlsx")).thenReturn(fakeExcelBytes);

        ResponseEntity<byte[]> response = controller.exportarReporte("xlsx", params);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(fakeExcelBytes);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment; filename=\"reporte_top_productos_");
        verify(reporteExportService).exportarReporte(params, "xlsx");
    }

    @Test
    @DisplayName("Debe exportar reporte a PDF con cabecera attachment correcta")
    void testExportarPdf() {
        ReporteConsultaParametros params = new ReporteConsultaParametros(
                TipoReporte.CRM_FUNNEL,
                null,
                null,
                null
        );
        byte[] fakePdfBytes = new byte[]{9, 8, 7, 6};

        when(reporteExportService.exportarReporte(params, "pdf")).thenReturn(fakePdfBytes);

        ResponseEntity<byte[]> response = controller.exportarReporte("pdf", params);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(fakePdfBytes);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment; filename=\"reporte_crm_funnel_");
        verify(reporteExportService).exportarReporte(params, "pdf");
    }

    @Test
    @DisplayName("Validar permisos de TipoReporte: Vendedor tiene permisos restringidos vs Admin")
    void testPermisosTipoReporte() {
        // Vendedor puede acceder a reportes operativos
        assertThat(TipoReporte.VENTAS_POR_FECHA.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();
        assertThat(TipoReporte.TOP_PRODUCTOS.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();
        assertThat(TipoReporte.PEDIDOS_RECIENTES.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();
        assertThat(TipoReporte.CRM_FUNNEL.esPermitidoParaRol("ROLE_VENDEDOR")).isTrue();

        // Vendedor NO puede acceder a métricas globales de la empresa
        assertThat(TipoReporte.KPIS_RESUMEN.esPermitidoParaRol("ROLE_VENDEDOR")).isFalse();
        assertThat(TipoReporte.VENTAS_POR_SUCURSAL.esPermitidoParaRol("ROLE_VENDEDOR")).isFalse();
        assertThat(TipoReporte.TOP_CLIENTES_CLV.esPermitidoParaRol("ROLE_VENDEDOR")).isFalse();

        // Admin Empresa tiene acceso total
        assertThat(TipoReporte.KPIS_RESUMEN.esPermitidoParaRol("ROLE_ADMIN_EMPRESA")).isTrue();
        assertThat(TipoReporte.VENTAS_POR_SUCURSAL.esPermitidoParaRol("ROLE_ADMIN_EMPRESA")).isTrue();
        assertThat(TipoReporte.TOP_CLIENTES_CLV.esPermitidoParaRol("ROLE_ADMIN_EMPRESA")).isTrue();
    }
}

