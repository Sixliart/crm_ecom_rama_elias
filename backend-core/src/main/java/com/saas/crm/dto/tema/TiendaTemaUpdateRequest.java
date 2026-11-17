package com.saas.crm.dto.tema;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TiendaTemaUpdateRequest {

    @NotBlank(message = "El color primario es obligatorio")
    private String colorPrimario;

    @NotBlank(message = "El color secundario es obligatorio")
    private String colorSecundario;

    @NotBlank(message = "El color de acento es obligatorio")
    private String colorAcento;

    @NotBlank(message = "El color de fondo es obligatorio")
    private String colorFondo;

    @NotBlank(message = "El color de texto es obligatorio")
    private String colorTexto;

    @NotBlank(message = "El color de inicio del degradado del hero es obligatorio")
    private String heroColorInicio;

    @NotBlank(message = "El color de fin del degradado del hero es obligatorio")
    private String heroColorFin;

    private String heroImagenUrl;

    @NotBlank(message = "La fuente de títulos es obligatoria")
    private String fuenteTitulos;

    @NotBlank(message = "La fuente de texto es obligatoria")
    private String fuenteTexto;

    private String logoUrl;
}

