package com.saas.crm.dto.email;

public record VerificacionEmailResponse(
        boolean verificado,
        String mensaje,
        String email,
        String nombreCompleto,
        String subdominio,
        String nombreEmpresa
) {}

