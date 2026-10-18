package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.tenant.TenantConfigResponse;
import com.saas.crm.dto.tenant.TenantConfigUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.service.TenantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantConfigControllerTest {

    @Mock
    private TenantService tenantService;

    @InjectMocks
    private TenantConfigController tenantConfigController;

    private Usuario usuarioAdminEmpresa;
    private Tenant tenant;
    private UUID tenantId;
    private UUID usuarioId;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();
        usuarioId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Innovadora");

        Rol rolAdmin = new Rol();
        rolAdmin.setId(2);
        rolAdmin.setNombre("ROLE_ADMIN_EMPRESA");

        usuarioAdminEmpresa = new Usuario();
        usuarioAdminEmpresa.setId(usuarioId);
        usuarioAdminEmpresa.setEmail("admin@innovadora.com");
        usuarioAdminEmpresa.setTenant(tenant);
        usuarioAdminEmpresa.setRol(rolAdmin);
    }

    @Test
    @DisplayName("GET /api/v1/admin/tenant/configuracion extrae tenantId estrictamente del usuario autenticado (Anti-IDOR)")
    void obtenerConfiguracion_adminEmpresa_antiIdor() {
        TenantConfigResponse mockResponse = new TenantConfigResponse(
                tenantId,
                "Empresa Innovadora",
                "innovadora",
                "https://cdn.test/logo.png",
                "#2563EB",
                "#0F172A",
                "BOB",
                "America/La_Paz",
                "es"
        );

        when(tenantService.obtenerConfiguracion(tenantId)).thenReturn(mockResponse);

        ResponseEntity<TenantConfigResponse> response = tenantConfigController.obtenerConfiguracion(usuarioAdminEmpresa);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().id()).isEqualTo(tenantId);
        assertThat(response.getBody().nombreComercial()).isEqualTo("Empresa Innovadora");
        verify(tenantService).obtenerConfiguracion(tenantId);
    }

    @Test
    @DisplayName("PUT /api/v1/admin/tenant/configuracion actualiza la configuración usando tenantId del usuario")
    void actualizarConfiguracion_adminEmpresa_exitoso() {
        TenantConfigUpdateRequest request = new TenantConfigUpdateRequest(
                "Empresa Innovadora Corp",
                "https://cdn.test/nuevo-logo.png",
                "#1D4ED8",
                "#1E293B",
                "USD",
                "America/New_York",
                "en"
        );

        TenantConfigResponse mockResponse = new TenantConfigResponse(
                tenantId,
                "Empresa Innovadora Corp",
                "innovadora",
                "https://cdn.test/nuevo-logo.png",
                "#1D4ED8",
                "#1E293B",
                "USD",
                "America/New_York",
                "en"
        );

        when(tenantService.actualizarConfiguracion(tenantId, request, usuarioId)).thenReturn(mockResponse);

        ResponseEntity<TenantConfigResponse> response = tenantConfigController.actualizarConfiguracion(usuarioAdminEmpresa, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().nombreComercial()).isEqualTo("Empresa Innovadora Corp");
        assertThat(response.getBody().moneda()).isEqualTo("USD");
        verify(tenantService).actualizarConfiguracion(tenantId, request, usuarioId);
    }

    @Test
    @DisplayName("Usuario sin tenant lanza BadRequestException")
    void obtenerConfiguracion_sinTenant_lanzaBadRequestException() {
        usuarioAdminEmpresa.setTenant(null);

        assertThatThrownBy(() -> tenantConfigController.obtenerConfiguracion(usuarioAdminEmpresa))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no está vinculado a ninguna empresa");

        verify(tenantService, never()).obtenerConfiguracion(any());
    }
}
