package com.saas.crm.security.campo;

import com.fasterxml.jackson.annotation.JsonFilter;
import com.fasterxml.jackson.databind.ser.impl.SimpleFilterProvider;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración global de Jackson para habilitar {@code campoFilter} en todas las serializaciones.
 */
@Configuration
public class JacksonCampoConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCampoCustomizer(CampoPropertyFilter campoPropertyFilter) {
        return builder -> {
            SimpleFilterProvider filterProvider = new SimpleFilterProvider();
            filterProvider.addFilter("campoFilter", campoPropertyFilter);
            filterProvider.setFailOnUnknownId(false);
            builder.filters(filterProvider);
            builder.mixIn(Object.class, CampoFilterMixIn.class);
        };
    }

    @JsonFilter("campoFilter")
    private interface CampoFilterMixIn {}
}

