package com.saas.crm.dto.tema;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TiendaTemaResponse {
    private UUID id;
    private UUID tenantId;
    private String colorPrimario;
    private String colorSecundario;
    private String colorAcento;
    private String colorFondo;
    private String colorTexto;
    private String heroColorInicio;
    private String heroColorFin;
    private String heroImagenUrl;
    private String fuenteTitulos;
    private String fuenteTexto;
    private String logoUrl;
}

