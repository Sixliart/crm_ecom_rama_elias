package com.saas.crm.dto.campo;

import com.saas.crm.domain.enums.NivelPermisoCampo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PermisoCampoItemDTO(
        @NotNull(message = "El rolId es obligatorio")
        Integer rolId,

        @NotBlank(message = "La claveCampo es obligatoria")
        String claveCampo,

        @NotNull(message = "El nivel es obligatorio")
        NivelPermisoCampo nivel
) {}

