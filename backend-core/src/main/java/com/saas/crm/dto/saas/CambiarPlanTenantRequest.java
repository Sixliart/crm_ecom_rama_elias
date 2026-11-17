package com.saas.crm.dto.saas;

import jakarta.validation.constraints.NotNull;

public record CambiarPlanTenantRequest(
        @NotNull(message = "El planSaaSId es obligatorio")
        Integer planSaaSId,

        Integer diasVigenciaAdicionales
) {}

