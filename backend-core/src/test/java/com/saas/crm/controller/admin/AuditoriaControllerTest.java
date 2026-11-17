package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.auditoria.BitacoraAuditoriaResponse;
import com.saas.crm.service.AuditoriaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditoriaControllerTest {

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private AuditoriaController auditoriaController;

    private Tenant tenant;
    private Usuario usuarioAdminEmpresa;
    private Usuario usuarioSuperAdmin;

    @BeforeEach
    void setUp() {
        tenant = new Tenant();
        tenant.setId(UUID.randomUUID());
        tenant.setNombreComercial("Empresa Test");

        Rol rolAdminEmpresa = new Rol();
        rolAdminEmpresa.setNombre("ROLE_ADMIN_EMPRESA");

        usuarioAdminEmpresa = new Usuario();
        usuarioAdminEmpresa.setId(UUID.randomUUID());
        usuarioAdminEmpresa.setEmail("admin@empresa.com");
        usuarioAdminEmpresa.setTenant(tenant);
        usuarioAdminEmpresa.setRol(rolAdminEmpresa);

        Rol rolSuperAdmin = new Rol();
        rolSuperAdmin.setNombre("ROLE_SUPER_ADMIN");

        usuarioSuperAdmin = new Usuario();
        usuarioSuperAdmin.setId(UUID.randomUUID());
        usuarioSuperAdmin.setEmail("super@saas.com");
        usuarioSuperAdmin.setRol(rolSuperAdmin);
    }

    @Test
    @DisplayName("Admin Empresa consulta auditoría y estrictamente usa su propio tenantId (Anti-IDOR)")
    void listarAuditoria_adminEmpresa_antiIdor() {
        Pageable pageable = PageRequest.of(0, 20);
        UUID idorAttemptTenantId = UUID.randomUUID(); // Intento de consultar otro tenant

        BitacoraAuditoriaResponse item = new BitacoraAuditoriaResponse(
                1L, tenant.getId(), usuarioAdminEmpresa.getId(),
                "admin@empresa.com", "Admin Test", "INICIO_SESION",
                "AUTH", "Ok", "127.0.0.1", LocalDateTime.now()
        );
        Page<BitacoraAuditoriaResponse> page = new PageImpl<>(List.of(item), pageable, 1);

        when(auditoriaService.listarPorTenant(eq(tenant.getId()), eq(pageable))).thenReturn(page);

        // Envía idorAttemptTenantId pero el controlador DEBE ignorarlo y usar tenant.getId()
        Page<BitacoraAuditoriaResponse> result = auditoriaController.listarAuditoria(
                usuarioAdminEmpresa, idorAttemptTenantId, pageable
        );

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        verify(auditoriaService).listarPorTenant(eq(tenant.getId()), eq(pageable));
    }

    @Test
    @DisplayName("Admin Empresa sin tenant lanza AccessDeniedException")
    void listarAuditoria_adminEmpresa_sinTenant_lanzaExcepcion() {
        Pageable pageable = PageRequest.of(0, 20);
        usuarioAdminEmpresa.setTenant(null);

        assertThatThrownBy(() -> auditoriaController.listarAuditoria(usuarioAdminEmpresa, null, pageable))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("sin empresa asociada");
    }

    @Test
    @DisplayName("SuperAdmin puede consultar con tenantId específico")
    void listarAuditoria_superAdmin_conTenantIdParam() {
        Pageable pageable = PageRequest.of(0, 20);
        UUID targetTenantId = UUID.randomUUID();

        Page<BitacoraAuditoriaResponse> page = new PageImpl<>(List.of(), pageable, 0);
        when(auditoriaService.listarPorTenant(eq(targetTenantId), eq(pageable))).thenReturn(page);

        Page<BitacoraAuditoriaResponse> result = auditoriaController.listarAuditoria(
                usuarioSuperAdmin, targetTenantId, pageable
        );

        assertThat(result).isNotNull();
        verify(auditoriaService).listarPorTenant(eq(targetTenantId), eq(pageable));
    }
}
