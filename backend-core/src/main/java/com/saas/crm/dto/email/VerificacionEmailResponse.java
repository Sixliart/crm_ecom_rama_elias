package com.saas.crm.dto.email;

public record VerificacionEmailResponse(
        boolean verificado,
        String mensaje,
        String email,
        String nombreCompleto,
        String subdominio,
        String nombreEmpresa,
        String tipo
) {
    public VerificacionEmailResponse(boolean verificado, String mensaje, String email, String nombreCompleto, String subdominio, String nombreEmpresa) {
        this(verificado, mensaje, email, nombreCompleto, subdominio, nombreEmpresa, "TENANT");
    }
}

