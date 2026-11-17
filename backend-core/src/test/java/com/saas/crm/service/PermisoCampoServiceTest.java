package com.saas.crm.service;

import com.saas.crm.domain.entity.CampoProtegido;
import com.saas.crm.domain.entity.PermisoCampo;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.NivelPermisoCampo;
import com.saas.crm.dto.campo.PermisoCampoItemDTO;
import com.saas.crm.repository.CampoProtegidoRepository;
import com.saas.crm.repository.PermisoCampoRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.security.campo.AccesoDenegadoCampoException;
import com.saas.crm.service.campo.PermisoCampoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermisoCampoServiceTest {

    @Mock
    private CampoProtegidoRepository campoProtegidoRepository;

    @Mock
    private PermisoCampoRepository permisoCampoRepository;

    @Mock
    private RolRepository rolRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private RolService rolService;

    @InjectMocks
    private PermisoCampoService permisoCampoService;

    private UUID tenantId;
    private Rol rolVendedor;
    private Rol rolCajero;
    private CampoProtegido campoCosto;
    private CampoProtegido campoEmail;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();

        rolVendedor = new Rol();
        rolVendedor.setId(3);
        rolVendedor.setNombre("ROLE_VENDEDOR");

        rolCajero = new Rol();
        rolCajero.setId(5);
        rolCajero.setNombre("ROLE_CAJERO");

        campoCosto = new CampoProtegido("producto.precioCosto", "producto", "Precio de Costo", true);
        campoEmail = new CampoProtegido("cliente.email", "cliente", "Email", false);
    }

    @Test
    @DisplayName("Debe retornar default del catálogo cuando no hay fila en permiso_campo: sensibles OCULTO, no sensibles EDICION")
    void testDefaultCatalogoCuandoNoHayFila() {
        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto, campoEmail));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 3)).thenReturn(Collections.emptyList());

        Map<String, NivelPermisoCampo> permisos = permisoCampoService.obtenerPermisosPorRol(tenantId, 3);

        // sensible = true -> OCULTO por defecto
        assertThat(permisos.get("producto.precioCosto")).isEqualTo(NivelPermisoCampo.OCULTO);
        // sensible = false -> EDICION por defecto
        assertThat(permisos.get("cliente.email")).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("Debe usar permiso explícito de BD sobre el default del catálogo")
    void testPermisoExplicitoDeBD() {
        Tenant tenant = new Tenant();
        tenant.setId(tenantId);

        PermisoCampo permisoExplicito = new PermisoCampo(tenant, rolVendedor, campoCosto, NivelPermisoCampo.LECTURA);

        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto, campoEmail));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 3)).thenReturn(List.of(permisoExplicito));

        Map<String, NivelPermisoCampo> permisos = permisoCampoService.obtenerPermisosPorRol(tenantId, 3);

        assertThat(permisos.get("producto.precioCosto")).isEqualTo(NivelPermisoCampo.LECTURA);
        assertThat(permisos.get("cliente.email")).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("Con varios roles, debe retornar el nivel más permisivo (EDICION > LECTURA > OCULTO)")
    void testVariosRolesResuelveElMasPermisivo() {
        Tenant tenant = new Tenant();
        tenant.setId(tenantId);

        // Rol Vendedor tiene LECTURA en precioCosto
        PermisoCampo pcVendedor = new PermisoCampo(tenant, rolVendedor, campoCosto, NivelPermisoCampo.LECTURA);
        // Rol Cajero tiene EDICION en precioCosto
        PermisoCampo pcCajero = new PermisoCampo(tenant, rolCajero, campoCosto, NivelPermisoCampo.EDICION);

        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 3)).thenReturn(List.of(pcVendedor));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 5)).thenReturn(List.of(pcCajero));

        Map<String, NivelPermisoCampo> permisos = permisoCampoService.obtenerPermisosPorRoles(tenantId, List.of(3, 5));

        // Debe ganar EDICION
        assertThat(permisos.get("producto.precioCosto")).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("Super Admin debe tener permiso EDICION en todos los campos")
    void testSuperAdminAccesoTotal() {
        Usuario superAdmin = new Usuario();
        superAdmin.setId(UUID.randomUUID());
        Rol rolSA = new Rol();
        rolSA.setId(1);
        rolSA.setNombre("ROLE_SUPER_ADMIN");
        superAdmin.setRol(rolSA);

        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto, campoEmail));

        Map<String, NivelPermisoCampo> permisos = permisoCampoService.obtenerPermisosUsuario(superAdmin);

        assertThat(permisos.get("producto.precioCosto")).isEqualTo(NivelPermisoCampo.EDICION);
        assertThat(permisos.get("cliente.email")).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("La caché por tenant y rol debe evitar consultas repetidas y limpiarse correctamente")
    void testCacheYLimpieza() {
        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 3)).thenReturn(Collections.emptyList());

        // Primera llamada: consulta repositorio
        permisoCampoService.obtenerPermisosPorRol(tenantId, 3);
        verify(permisoCampoRepository, times(1)).findByTenantIdAndRolId(tenantId, 3);

        // Segunda llamada: debe salir de caché sin consultar repositorio
        permisoCampoService.obtenerPermisosPorRol(tenantId, 3);
        verify(permisoCampoRepository, times(1)).findByTenantIdAndRolId(tenantId, 3);

        // Limpiar caché
        permisoCampoService.limpiarCache(tenantId);

        // Tercera llamada tras invalidación: debe volver a consultar repositorio
        permisoCampoService.obtenerPermisosPorRol(tenantId, 3);
        verify(permisoCampoRepository, times(2)).findByTenantIdAndRolId(tenantId, 3);
    }

    @Test
    @DisplayName("validarPermisoEdicion debe lanzar AccesoDenegadoCampoException si no tiene EDICION")
    void testValidarPermisoEdicionLanzaExcepcion() {
        Tenant tenant = new Tenant();
        tenant.setId(tenantId);

        Usuario usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setTenant(tenant);
        usuario.setRol(rolVendedor);

        // Vendedor solo tiene LECTURA en precioCosto
        PermisoCampo pc = new PermisoCampo(tenant, rolVendedor, campoCosto, NivelPermisoCampo.LECTURA);
        when(campoProtegidoRepository.findAll()).thenReturn(List.of(campoCosto));
        when(permisoCampoRepository.findByTenantIdAndRolId(tenantId, 3)).thenReturn(List.of(pc));

        assertThatThrownBy(() -> permisoCampoService.validarPermisoEdicion(usuario, "producto.precioCosto"))
                .isInstanceOf(AccesoDenegadoCampoException.class);
    }
}

