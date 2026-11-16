package com.saas.crm.dto.dashboard;

import com.saas.crm.domain.enums.Widget;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Respuesta genérica estructurada para el consumo de datos de cualquier Widget en el Dashboard.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardWidgetResponseDTO {

    private String widget;
    private String codigo;
    private String titulo;
    private String descripcion;
    private String tipoVisual;
    private Object datos;
    private Map<String, Object> metadata;

    public static DashboardWidgetResponseDTO fromWidget(Widget w, Object datos, Map<String, Object> metadata) {
        return fromWidget(w, w.getTitulo(), datos, metadata);
    }

    public static DashboardWidgetResponseDTO fromWidget(Widget w, String tituloDinamico, Object datos, Map<String, Object> metadata) {
        return DashboardWidgetResponseDTO.builder()
                .widget(w.name())
                .codigo(w.getCodigo())
                .titulo(tituloDinamico != null && !tituloDinamico.isBlank() ? tituloDinamico : w.getTitulo())
                .descripcion(w.getDescripcion())
                .tipoVisual(w.getTipoVisual())
                .datos(datos)
                .metadata(metadata)
                .build();
    }
}
