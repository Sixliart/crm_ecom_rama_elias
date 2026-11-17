package com.saas.crm.security.campo;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.PropertyWriter;
import com.fasterxml.jackson.databind.ser.impl.SimpleBeanPropertyFilter;
import com.saas.crm.service.campo.PermisoCampoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Filtro de Jackson registrado con el identificador {@code campoFilter}.
 *
 * <p>Inspecciona las propiedades serializadas para detectar la anotación {@link CampoProtegido}.
 * Si la propiedad está protegida y el usuario autenticado no posee al menos nivel de {@code LECTURA},
 * el campo es completamente omitido de la respuesta JSON.</p>
 */
@Component("campoFilter")
@Slf4j
public class CampoPropertyFilter extends SimpleBeanPropertyFilter {

    private final PermisoCampoService permisoCampoService;

    public CampoPropertyFilter(@Lazy PermisoCampoService permisoCampoService) {
        this.permisoCampoService = permisoCampoService;
    }

    @Override
    public void serializeAsField(Object pojo, JsonGenerator jgen, SerializerProvider provider, PropertyWriter writer) throws Exception {
        CampoProtegido ann = writer.findAnnotation(CampoProtegido.class);
        if (ann == null) {
            ann = writer.getAnnotation(CampoProtegido.class);
        }

        if (ann != null) {
            String clave = ann.value();
            if (!permisoCampoService.tienePermisoLecturaActual(clave)) {
                if (!jgen.canOmitFields()) {
                    writer.serializeAsOmittedField(pojo, jgen, provider);
                }
                // Campo omitido de la respuesta JSON por falta de permiso de lectura
                return;
            }
        }

        super.serializeAsField(pojo, jgen, provider, writer);
    }
}

