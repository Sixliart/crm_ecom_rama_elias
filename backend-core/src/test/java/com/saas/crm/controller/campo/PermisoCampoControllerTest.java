package com.saas.crm.controller.campo;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.NivelPermisoCampo;
import com.saas.crm.dto.campo.CampoProtegidoResponse;
import com.saas.crm.dto.campo.MatrizPermisosCampoResponse;
import com.saas.crm.dto.campo.PermisoCampoItemDTO;
import com.saas.crm.dto.rol.RolResponse;
import com.saas.crm.service.campo.PermisoCampoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermisoCampoControllerTest {

    @Mock
    private PermisoCampoService permisoCampoService;

    @InjectMocks
    private PermisoCampoController controller;

    private UUID tenantId;
    private Tenant tenant;
    private Rol rolAdmin;
    private Usuario usuarioAuth;

    @BeforeEach
    void setUp() {
        tenantId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);

        rolAdmin = new Rol();
        rolAdmin.setId(2);
        rolAdmin.setNombre("ROLE_ADMIN_EMPRESA");

        usuarioAuth = new Usuario();
        usuarioAuth.setId(UUID.randomUUID());
        usuarioAuth.setTenant(tenant);
        usuarioAuth.setRol(rolAdmin);
    }

    @Test
    @DisplayName("GET /api/permisos/campos/me debe retornar mapa de permisos efectivos del usuario actual")
    void testObtenerMisPermisos() {
        Map<String, NivelPermisoCampo> permisos = Map.of(
                "producto.precioCosto", NivelPermisoCampo.OCULTO,
                "cliente.email", NivelPermisoCampo.EDICION
        );

        when(permisoCampoService.obtenerPermisosUsuario(usuarioAuth)).thenReturn(permisos);

        ResponseEntity<Map<String, NivelPermisoCampo>> response = controller.obtenerMisPermisos(usuarioAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("producto.precioCosto")).isEqualTo(NivelPermisoCampo.OCULTO);
        assertThat(response.getBody().get("cliente.email")).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("GET /api/permisos/campos/me lanza 401 si usuario es null")
    void testObtenerMisPermisosSinUsuarioLanza401() {
        assertThatThrownBy(() -> controller.obtenerMisPermisos(null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Usuario no autenticado");
    }

    @Test
    @DisplayName("GET /api/permisos/campos debe retornar matriz completa de roles y campos")
    void testObtenerMatrizPermisos() {
        MatrizPermisosCampoResponse matriz = new MatrizPermisosCampoResponse(
                List.of(new CampoProtegidoResponse("producto.precioCosto", "producto", "Precio de Costo", true)),
                List.of(new RolResponse(2, "ROLE_ADMIN_EMPRESA", null, List.of(), true)),
                List.of(new PermisoCampoItemDTO(2, "producto.precioCosto", NivelPermisoCampo.EDICION))
        );

        when(permisoCampoService.obtenerMatrizPermisos(tenantId)).thenReturn(matriz);

        ResponseEntity<MatrizPermisosCampoResponse> response = controller.obtenerMatrizPermisos(usuarioAuth, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().campos()).hasSize(1);
        assertThat(response.getBody().campos().get(0).clave()).isEqualTo("producto.precioCosto");
        assertThat(response.getBody().permisos().get(0).nivel()).isEqualTo(NivelPermisoCampo.EDICION);
    }

    @Test
    @DisplayName("PUT /api/permisos/campos debe actualizar asignaciones y retornar matriz")
    void testActualizarPermisos() {
        List<PermisoCampoItemDTO> items = List.of(
                new PermisoCampoItemDTO(3, "producto.precioCosto", NivelPermisoCampo.LECTURA)
        );

        MatrizPermisosCampoResponse matriz = new MatrizPermisosCampoResponse(
                List.of(new CampoProtegidoResponse("producto.precioCosto", "producto", "Precio de Costo", true)),
                List.of(new RolResponse(3, "ROLE_VENDEDOR", tenantId, List.of(), false)),
                items
        );

        when(permisoCampoService.obtenerMatrizPermisos(tenantId)).thenReturn(matriz);

        ResponseEntity<MatrizPermisosCampoResponse> response = controller.actualizarPermisos(usuarioAuth, null, items);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().permisos().get(0).nivel()).isEqualTo(NivelPermisoCampo.LECTURA);

        verify(permisoCampoService).actualizarPermisos(eq(tenantId), eq(items));
    }
}
