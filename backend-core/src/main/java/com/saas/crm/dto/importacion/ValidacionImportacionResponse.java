package com.saas.crm.dto.importacion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidacionImportacionResponse {
    private boolean valido;
    private int totalFilas;
    private Map<String, Integer> filasPorEntidad;
    private List<ErrorImportacionDTO> errores;
    private List<AdvertenciaImportacionDTO> advertencias;
    private boolean tieneDatosExistentes;
    private Map<String, Long> resumenDatosExistentes;
}

