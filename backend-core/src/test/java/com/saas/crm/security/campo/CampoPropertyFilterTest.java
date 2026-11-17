package com.saas.crm.security.campo;

import com.fasterxml.jackson.annotation.JsonFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ser.impl.SimpleFilterProvider;
import com.saas.crm.service.campo.PermisoCampoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CampoPropertyFilterTest {

    @Mock
    private PermisoCampoService permisoCampoService;

    private ObjectMapper objectMapper;

    @JsonFilter("campoFilter")
    private interface TestMixIn {}

    public record ProductoDto(
            String nombre,
            @CampoProtegido("producto.precioCosto")
            BigDecimal costo,
            BigDecimal precio
    ) {}

    @BeforeEach
    void setUp() {
        CampoPropertyFilter filter = new CampoPropertyFilter(permisoCampoService);
        SimpleFilterProvider filterProvider = new SimpleFilterProvider();
        filterProvider.addFilter("campoFilter", filter);
        filterProvider.setFailOnUnknownId(false);

        objectMapper = new ObjectMapper();
        objectMapper.setFilterProvider(filterProvider);
        objectMapper.addMixIn(Object.class, TestMixIn.class);
    }

    @Test
    @DisplayName("Debe omitir el campo protegido si el usuario NO tiene permiso de lectura")
    void testOmitirCampoSinLectura() throws Exception {
        when(permisoCampoService.tienePermisoLecturaActual("producto.precioCosto")).thenReturn(false);

        ProductoDto dto = new ProductoDto("Laptop Pro", new BigDecimal("1500.00"), new BigDecimal("2000.00"));
        String json = objectMapper.writeValueAsString(dto);

        assertThat(json).contains("\"nombre\":\"Laptop Pro\"");
        assertThat(json).contains("\"precio\":2000.00");
        assertThat(json).doesNotContain("costo");
    }

    @Test
    @DisplayName("Debe incluir el campo protegido si el usuario TIENE permiso de lectura")
    void testIncluirCampoConLectura() throws Exception {
        when(permisoCampoService.tienePermisoLecturaActual("producto.precioCosto")).thenReturn(true);

        ProductoDto dto = new ProductoDto("Laptop Pro", new BigDecimal("1500.00"), new BigDecimal("2000.00"));
        String json = objectMapper.writeValueAsString(dto);

        assertThat(json).contains("\"nombre\":\"Laptop Pro\"");
        assertThat(json).contains("\"precio\":2000.00");
        assertThat(json).contains("\"costo\":1500.00");
    }
}

