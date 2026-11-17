package com.saas.crm.dto.reporte.asistente;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload recibido en POST /api/reportes/consultar.
 */
public record ReporteTextoRequest(
        @NotBlank(message = "El texto de la consulta no puede estar vacío.")
        String texto
) {}

