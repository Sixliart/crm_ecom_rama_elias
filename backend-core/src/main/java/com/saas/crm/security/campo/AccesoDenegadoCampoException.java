package com.saas.crm.security.campo;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Excepción lanzada cuando un usuario intenta acceder o modificar un campo protegido
 * sin contar con el nivel de permiso requerido (HTTP 403 Forbidden).
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class AccesoDenegadoCampoException extends RuntimeException {

    private final String claveCampo;

    public AccesoDenegadoCampoException(String claveCampo) {
        super("Acceso denegado: no cuenta con permisos suficientes para el campo protegido '" + claveCampo + "'.");
        this.claveCampo = claveCampo;
    }

    public AccesoDenegadoCampoException(String claveCampo, String mensajePersonalizado) {
        super(mensajePersonalizado);
        this.claveCampo = claveCampo;
    }

    public String getClaveCampo() {
        return claveCampo;
    }
}

