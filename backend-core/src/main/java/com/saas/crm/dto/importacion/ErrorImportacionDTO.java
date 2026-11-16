package com.saas.crm.dto.importacion;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorImportacionDTO {
    private int fila;
    private String entidad;
    private String campo;
    private String motivo;
}

