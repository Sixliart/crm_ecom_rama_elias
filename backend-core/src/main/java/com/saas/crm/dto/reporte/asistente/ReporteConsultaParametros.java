package com.saas.crm.dto.reporte.asistente;

import com.saas.crm.domain.enums.TipoReporte;

import java.time.LocalDate;

/**
 * Parámetros estructurados para la ejecución y exportación de reportes.
 *
 * <p>Soporta tanto consultas estándar predefinidas (tipo, fechas, límite) como
 * consultas dinámicas supervisadas generadas por el asistente analítico de IA,
 * incluyendo la conclusión o análisis ejecutivo en lenguaje natural.</p>
 */
public record ReporteConsultaParametros(
        TipoReporte tipo,
        LocalDate desde,
        LocalDate hasta,
        Integer limite,
        String sqlGenerado,
        String hmacFirma,
        String consultaTexto,
        String conclusion
) {
    /**
     * Constructor de compatibilidad para consultas estándar fijas.
     */
    public ReporteConsultaParametros(TipoReporte tipo, LocalDate desde, LocalDate hasta, Integer limite) {
        this(tipo, desde, hasta, limite, null, null, null, null);
    }

    /**
     * Constructor para consultas dinámicas sin conclusión previa.
     */
    public ReporteConsultaParametros(TipoReporte tipo, LocalDate desde, LocalDate hasta, Integer limite,
                                     String sqlGenerado, String hmacFirma, String consultaTexto) {
        this(tipo, desde, hasta, limite, sqlGenerado, hmacFirma, consultaTexto, null);
    }
}
