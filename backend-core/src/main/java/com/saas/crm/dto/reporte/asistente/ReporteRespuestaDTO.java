package com.saas.crm.dto.reporte.asistente;

import java.util.List;

/**
 * Estructura de respuesta tabular para el frontend.
 *
 * <p>Devuelve {titulo, columnas, filas, parametros, conclusion} permitiendo
 * presentar la información tabular junto con un análisis ejecutivo en lenguaje natural.</p>
 */
public record ReporteRespuestaDTO(
        String titulo,
        List<String> columnas,
        List<List<String>> filas,
        ReporteConsultaParametros parametros,
        String conclusion
) {
    /**
     * Constructor de compatibilidad para llamadas sin conclusión explícita.
     */
    public ReporteRespuestaDTO(String titulo, List<String> columnas, List<List<String>> filas,
                               ReporteConsultaParametros parametros) {
        this(titulo, columnas, filas, parametros, parametros != null ? parametros.conclusion() : null);
    }
}
