package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.ImportacionAuditoria;
import com.saas.crm.dto.importacion.ResultadoImportacionResponse;
import com.saas.crm.dto.importacion.ValidacionImportacionResponse;
import com.saas.crm.repository.ImportacionAuditoriaRepository;
import com.saas.crm.security.TenantContext;
import com.saas.crm.service.ImportacionMasivaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Controlador REST para la gestión de importaciones masivas de datos vía CSV.
 *
 * <p>Reglas de seguridad estrictas:
 * <ul>
 *   <li>Exclusivo para el rol {@code ROLE_ADMIN_EMPRESA}.</li>
 *   <li>El {@code tenantId} se resuelve siempre de forma segura en el servidor a través de {@link TenantContext}.</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping("/api/v1/admin/importacion")
@PreAuthorize("hasRole('ADMIN_EMPRESA')")
@RequiredArgsConstructor
public class ImportacionController {

    private final ImportacionMasivaService importacionMasivaService;
    private final ImportacionAuditoriaRepository importacionAuditoriaRepository;

    /**
     * Descarga la plantilla CSV oficial con los encabezados unificados y filas de muestra.
     */
    @GetMapping("/plantilla")
    public ResponseEntity<byte[]> descargarPlantilla() {
        byte[] csvData = importacionMasivaService.generarPlantillaCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plantilla-importacion.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }

    /**
     * Procesa el archivo en modo simulación (Dry Run).
     * No almacena nada en la base de datos y retorna los errores/advertencias detectados.
     */
    @PostMapping(value = "/validar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ValidacionImportacionResponse> validarCsv(
            @RequestParam("archivo") MultipartFile archivo) {
        ValidacionImportacionResponse response = importacionMasivaService.validarArchivoCsv(archivo);
        return ResponseEntity.ok(response);
    }

    /**
     * Ejecuta la importación masiva en UNA ÚNICA TRANSACCIÓN con rollback garantizado.
     *
     * @param archivo archivo CSV a importar
     * @param modo    "AGREGAR" para unir con existentes, "REEMPLAZAR" para purgar datos del tenant
     */
    @PostMapping(value = "/ejecutar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResultadoImportacionResponse> ejecutarImportacion(
            @RequestParam("archivo") MultipartFile archivo,
            @RequestParam(value = "modo", defaultValue = "AGREGAR") String modo) {
        ResultadoImportacionResponse response = importacionMasivaService.ejecutarImportacion(archivo, modo);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Lista el historial de auditoría de importaciones realizadas por el tenant actual.
     */
    @GetMapping("/historial")
    public ResponseEntity<List<ImportacionAuditoria>> obtenerHistorial() {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(importacionAuditoriaRepository.findByTenantIdOrderByFechaHoraDesc(tenantId));
    }
}

