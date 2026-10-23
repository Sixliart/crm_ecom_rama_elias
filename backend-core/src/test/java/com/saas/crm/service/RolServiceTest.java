package com.saas.crm.service;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.rol.RolResponse;
import com.saas.crm.repository.PermisoRepository;
import com.saas.crm.repository.RolPermisoRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.TenantRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolServiceTest {

    @Mock
    private RolRepository rolRepository;

    @Mock
    private PermisoRepository permisoRepository;

    @Mock
    private RolPermisoRepository rolPermisoRepository;

    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private RolService rolService;

    @Test
    @DisplayName("listarRolesPorTenant excluye ROLE_SUPER_ADMIN y ROLE_CLIENTE y retorna roles operativos y personalizados")
    void listarRolesPorTenant_filtraRolesExcluidos() {
        UUID tenantId = UUID.randomUUID();
        Tenant tenant = new Tenant();
        tenant.setId(tenantId);

        // Rol personalizado del tenant
        Rol rolCustom = new Rol();
        rolCustom.setId(10);
        rolCustom.setNombre("ROL_SUPERVISOR_OPERATIVO");
        rolCustom.setTenant(tenant);

        // Roles globales en el sistema (tenant_id IS NULL)
        Rol rolSuperAdmin = new Rol();
        rolSuperAdmin.setId(1);
        rolSuperAdmin.setNombre("ROLE_SUPER_ADMIN");

        Rol rolAdminEmpresa = new Rol();
        rolAdminEmpresa.setId(2);
        rolAdminEmpresa.setNombre("ROLE_ADMIN_EMPRESA");

        Rol rolVendedor = new Rol();
        rolVendedor.setId(3);
        rolVendedor.setNombre("ROLE_VENDEDOR");

        Rol rolCliente = new Rol();
        rolCliente.setId(4);
        rolCliente.setNombre("ROLE_CLIENTE");

        Rol rolCajero = new Rol();
        rolCajero.setId(5);
        rolCajero.setNombre("ROLE_CAJERO");

        when(rolRepository.findByTenantId(tenantId)).thenReturn(new ArrayList<>(List.of(rolCustom)));
        when(rolRepository.findByTenantIdIsNull()).thenReturn(List.of(rolSuperAdmin, rolAdminEmpresa, rolVendedor, rolCliente, rolCajero));
        when(rolPermisoRepository.findByRolId(org.mockito.ArgumentMatchers.anyInt())).thenReturn(Collections.emptyList());

        List<RolResponse> resultado = rolService.listarRolesPorTenant(tenantId);

        assertThat(resultado).hasSize(4);
        List<String> nombres = resultado.stream().map(RolResponse::nombre).toList();
        assertThat(nombres).containsExactlyInAnyOrder(
                "ROL_SUPERVISOR_OPERATIVO",
                "ROLE_ADMIN_EMPRESA",
                "ROLE_VENDEDOR",
                "ROLE_CAJERO"
        );
        assertThat(nombres).doesNotContain("ROLE_SUPER_ADMIN", "ROLE_CLIENTE");
    }

    @Test
    @DisplayName("obtenerRol lanza 404 si se intenta consultar ROLE_SUPER_ADMIN o ROLE_CLIENTE")
    void obtenerRol_lanza404ParaRolesExcluidos() {
        UUID tenantId = UUID.randomUUID();

        Rol rolSuperAdmin = new Rol();
        rolSuperAdmin.setId(1);
        rolSuperAdmin.setNombre("ROLE_SUPER_ADMIN");

        when(rolRepository.findById(1)).thenReturn(Optional.of(rolSuperAdmin));

        assertThatThrownBy(() -> rolService.obtenerRol(1, tenantId))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Rol no encontrado en el tenant.");
    }
}
