package com.saas.crm.dto.importacion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoImportacionResponse {
    private boolean exito;
    private String mensaje;
    private int totalProcesado;
    private Map<String, Integer> resumenPorEntidad;
    private long tiempoMs;
    private String modo;
}

