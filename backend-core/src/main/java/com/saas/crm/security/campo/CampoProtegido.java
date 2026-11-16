package com.saas.crm.security.campo;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Anotación para marcar campos o métodos cuya visualización y modificación
 * están sujetas a permisos a nivel de campo (Field-Level Permissions).
 *
 * <p>Ejemplo: {@code @CampoProtegido("producto.precioCosto")}</p>
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CampoProtegido {

    /**
     * Clave única del catálogo que identifica al campo protegido (e.g. "producto.precioCosto").
     */
    String value();
}

