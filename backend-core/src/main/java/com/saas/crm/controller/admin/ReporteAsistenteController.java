package com.saas.crm.controller.admin;

import com.saas.crm.domain.enums.TipoReporte;
import com.saas.crm.dto.reporte.asistente.ReporteConsultaParametros;
import com.saas.crm.dto.reporte.asistente.ReporteRespuestaDTO;
import com.saas.crm.dto.reporte.asistente.ReporteTextoRequest;
import com.saas.crm.service.reporte.ReporteAiParserService;
import com.saas.crm.service.reporte.ReporteExportService;
import com.saas.crm.service.reporte.ReporteQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controlador REST para el Asistente Inteligente de Reportes por Texto y Voz.
 *
 * <p>Mapea las rutas:
 * <ul>
 *   <li>{@code POST /api/reportes/consultar}</li>
 *   <li>{@code POST /api/reportes/exportar?formato=pdf|xlsx}</li>
 * </ul>
 *
 * <p>Compatible con roles {@code ROLE_ADMIN_EMPRESA}, {@code ROLE_SUPER_ADMIN} y {@code ROLE_VENDEDOR}.
 * La validación granular de tipo de reporte vs rol y el filtrado multi-tenant se efectúan en la capa de servicio.</p>
 */
@RestController
@RequestMapping({"/api/reportes", "/api/v1/reportes"})
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN_EMPRESA', 'SUPER_ADMIN', 'VENDEDOR')")
public class ReporteAsistenteController {

    private final ReporteAiParserService reporteAiParserService;
    private final ReporteQueryService reporteQueryService;
    private final ReporteExportService reporteExportService;

    /**
     * Endpoint (1): Consulta de reporte en lenguaje natural (texto o transcripción de voz).
     *
     * <p>Gemini traduce el pedido en un JSON {tipo, desde, hasta, limite}.
     * El servidor ejecuta la query fija correspondiente filtrada por tenant y rol.</p>
     *
     * @param request payload con {@code { "texto": "..." }}
     * @return {@link ReporteRespuestaDTO} con {titulo, columnas, filas, parametros}
     */
    @PostMapping("/consultar")
    public ResponseEntity<ReporteRespuestaDTO> consultarReporte(
            @RequestBody(required = false) ReporteTextoRequest request) {

        if (request == null || request.texto() == null || request.texto().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Por favor, escribe o dicta tu consulta en el recuadro.");
        }

        log.info("Procesando consulta al asistente de reportes: {}", request.texto());

        // 1. Usar Gemini y Text-to-SQL supervisado para interpretar y generar consulta segura
        ReporteConsultaParametros parametros = reporteAiParserService.interpretarConsulta(request.texto());

        // 2. Ejecutar la query supervisada en Spring Boot validando tenantId y rol
        ReporteRespuestaDTO respuesta = reporteQueryService.ejecutarReporte(parametros);

        // 3. Generar síntesis ejecutiva y conclusiones en lenguaje natural orientadas a negocio
        String conclusion = reporteAiParserService.sintetizarConclusion(
                request.texto(),
                respuesta.titulo(),
                respuesta.columnas(),
                respuesta.filas()
        );

        // 4. Adjuntar la conclusión a los parámetros para persistirla en la exportación (PDF/XLSX)
        ReporteConsultaParametros paramsConConclusion = new ReporteConsultaParametros(
                parametros.tipo(),
                parametros.desde(),
                parametros.hasta(),
                parametros.limite(),
                parametros.sqlGenerado(),
                parametros.hmacFirma(),
                parametros.consultaTexto(),
                conclusion
        );

        ReporteRespuestaDTO respuestaFinal = new ReporteRespuestaDTO(
                respuesta.titulo(),
                respuesta.columnas(),
                respuesta.filas(),
                paramsConConclusion,
                conclusion
        );

        return ResponseEntity.ok(respuestaFinal);
    }

    /**
     * Endpoint (4): Exportación de reportes a PDF o Excel XLSX.
     *
     * <p>Repite la query fija en el servidor para garantizar integridad y aislamiento multi-tenant.</p>
     *
     * @param formato    "pdf" o "xlsx"
     * @param parametros parámetros estructurados del reporte a exportar
     * @return archivo binario con headers de descarga attachment
     */
    @PostMapping("/exportar")
    public ResponseEntity<byte[]> exportarReporte(
            @RequestParam(defaultValue = "xlsx") String formato,
            @RequestBody ReporteConsultaParametros parametros) {

        log.info("Exportando reporte tipo: {} a formato: {}", parametros.tipo(), formato);

        byte[] contenido = reporteExportService.exportarReporte(parametros, formato);

        String extension = "pdf".equalsIgnoreCase(formato) ? "pdf" : "xlsx";
        MediaType mediaType = "pdf".equalsIgnoreCase(formato)
                ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

        String nombreArchivo = String.format("reporte_%s_%d.%s",
                parametros.tipo() != null ? parametros.tipo().name().toLowerCase() : "general",
                System.currentTimeMillis(),
                extension);

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombreArchivo + "\"")
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .body(contenido);
    }
}

