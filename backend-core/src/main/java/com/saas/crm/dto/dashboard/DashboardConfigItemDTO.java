package com.saas.crm.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Representa la configuración personalizada de un Widget para el usuario (orden, visibilidad).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardConfigItemDTO {

    private String widget;
    private String titulo;
    private String descripcion;
    private String tipoVisual;
    private Integer orden;
    private Boolean activo;
    private Boolean permitido;
    private String configuracionJson;
}

