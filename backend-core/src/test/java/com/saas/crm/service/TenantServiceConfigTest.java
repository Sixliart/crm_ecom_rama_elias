package com.saas.crm.service;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.tenant.TenantConfigResponse;
import com.saas.crm.dto.tenant.TenantConfigUpdateRequest;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantServiceConfigTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private PlanSaaSRepository planSaaSRepository;

    @Mock
    private AuditoriaService auditoriaService;

    @Mock
    private com.saas.crm.repository.TiendaTemaRepository tiendaTemaRepository;

    @Mock
    private org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate jdbcTemplate;

    @InjectMocks
    private TenantService tenantService;

    private UUID tenantId;
    private UUID usuarioId;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        usuarioId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Corporación Global");
        tenant.setSubdominio("global");
        tenant.setLogoUrl("https://cdn.test/logo.png");
        tenant.setColorPrimario("#1E40AF");
        tenant.setColorSecundario("#0F172A");
        tenant.setMoneda("USD");
        tenant.setZonaHoraria("America/New_York");
        tenant.setIdioma("en");
    }

    @Test
    @DisplayName("obtenerConfiguracion devuelve el DTO TenantConfigResponse correspondiente")
    void obtenerConfiguracion_exitoso() {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        TenantConfigResponse response = tenantService.obtenerConfiguracion(tenantId);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(tenantId);
        assertThat(response.nombreComercial()).isEqualTo("Corporación Global");
        assertThat(response.subdominio()).isEqualTo("global");
        assertThat(response.logoUrl()).isEqualTo("https://cdn.test/logo.png");
        assertThat(response.colorPrimario()).isEqualTo("#1E40AF");
        assertThat(response.colorSecundario()).isEqualTo("#0F172A");
        assertThat(response.moneda()).isEqualTo("USD");
        assertThat(response.zonaHoraria()).isEqualTo("America/New_York");
        assertThat(response.idioma()).isEqualTo("en");

        verify(tenantRepository).findById(tenantId);
    }

    @Test
    @DisplayName("obtenerConfiguracion para tenant no encontrado lanza ResourceNotFoundException")
    void obtenerConfiguracion_noExiste_lanzaResourceNotFoundException() {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tenantService.obtenerConfiguracion(tenantId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Tenant no encontrado");
    }

    @Test
    @DisplayName("actualizarConfiguracion modifica atributos, persiste y registra evento en AuditoriaService")
    void actualizarConfiguracion_exitoso() {
        TenantConfigUpdateRequest request = new TenantConfigUpdateRequest(
                "Corporación Global Renovada",
                "https://cdn.test/new-logo.png",
                "#2563EB",
                "#1E293B",
                "BOB",
                "America/La_Paz",
                "es"
        );

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(tenantRepository.save(any(Tenant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TenantConfigResponse response = tenantService.actualizarConfiguracion(tenantId, request, usuarioId);

        assertThat(response).isNotNull();
        assertThat(response.nombreComercial()).isEqualTo("Corporación Global Renovada");
        assertThat(response.logoUrl()).isEqualTo("https://cdn.test/new-logo.png");
        assertThat(response.colorPrimario()).isEqualTo("#2563EB");
        assertThat(response.colorSecundario()).isEqualTo("#1E293B");
        assertThat(response.moneda()).isEqualTo("BOB");
        assertThat(response.zonaHoraria()).isEqualTo("America/La_Paz");
        assertThat(response.idioma()).isEqualTo("es");

        verify(tenantRepository).save(tenant);
        verify(auditoriaService).registrarEvento(
                eq(tenantId),
                eq(usuarioId),
                eq("ACTUALIZAR_CONFIGURACION"),
                eq("TENANT"),
                contains("Corporación Global Renovada"),
                isNull()
        );
    }

    @Test
    @DisplayName("eliminarTenantYDatos elimina cascada y registra evento en auditoría")
    void eliminarTenantYDatos_exitoso() {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));

        tenantService.eliminarTenantYDatos(tenantId, usuarioId, "127.0.0.1");

        verify(jdbcTemplate, atLeast(15)).update(anyString(), any(org.springframework.jdbc.core.namedparam.MapSqlParameterSource.class));
        verify(auditoriaService).registrarEvento(
                isNull(),
                eq(usuarioId),
                eq("ELIMINAR_TENANT"),
                eq("SAAS_TENANT"),
                contains("Corporación Global"),
                eq("127.0.0.1")
        );
    }

    @Test
    @DisplayName("eliminarTenantYDatos lanza ResourceNotFoundException cuando el tenant no existe")
    void eliminarTenantYDatos_tenantNoExiste_lanzaResourceNotFoundException() {
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tenantService.eliminarTenantYDatos(tenantId, usuarioId, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Tenant no encontrado");
    }
}
