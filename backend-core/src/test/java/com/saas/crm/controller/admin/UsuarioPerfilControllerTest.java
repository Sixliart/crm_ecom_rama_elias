package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.CambiarPasswordRequest;
import com.saas.crm.dto.usuario.UsuarioPerfilResponse;
import com.saas.crm.dto.usuario.UsuarioPerfilUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.service.UsuarioPerfilService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioPerfilControllerTest {

    @Mock
    private UsuarioPerfilService usuarioPerfilService;

    @InjectMocks
    private UsuarioPerfilController usuarioPerfilController;

    private Usuario usuarioAuth;
    private UUID usuarioId;
    private UUID tenantId;

    @BeforeEach
    void setUp() {
        usuarioId = UUID.randomUUID();
        tenantId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Test");

        Rol rol = new Rol();
        rol.setId(2);
        rol.setNombre("ROLE_ADMIN_EMPRESA");

        usuarioAuth = new Usuario();
        usuarioAuth.setId(usuarioId);
        usuarioAuth.setEmail("usuario@test.com");
        usuarioAuth.setNombreCompleto("Usuario Test");
        usuarioAuth.setTenant(tenant);
        usuarioAuth.setRol(rol);
    }

    @Test
    @DisplayName("GET /api/v1/usuarios/me devuelve el perfil del usuario autenticado")
    void obtenerPerfil_exitoso() {
        UsuarioPerfilResponse mockResponse = new UsuarioPerfilResponse(
                usuarioId,
                "Usuario Test",
                "usuario@test.com",
                "Gerente",
                "+591 70000000",
                "https://cdn.test/avatar.jpg",
                "ROLE_ADMIN_EMPRESA",
                tenantId,
                "Empresa Test"
        );

        when(usuarioPerfilService.obtenerPerfil(usuarioId)).thenReturn(mockResponse);

        ResponseEntity<UsuarioPerfilResponse> response = usuarioPerfilController.obtenerPerfil(usuarioAuth);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().email()).isEqualTo("usuario@test.com");
        verify(usuarioPerfilService).obtenerPerfil(usuarioId);
    }

    @Test
    @DisplayName("GET /api/v1/usuarios/me sin usuario autenticado lanza BadRequestException")
    void obtenerPerfil_sinUsuario_lanzaBadRequestException() {
        assertThatThrownBy(() -> usuarioPerfilController.obtenerPerfil(null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("No se encontró una sesión de usuario autenticada");
    }

    @Test
    @DisplayName("PUT /api/v1/usuarios/me actualiza perfil y retorna 200 OK")
    void actualizarPerfil_exitoso() {
        UsuarioPerfilUpdateRequest request = new UsuarioPerfilUpdateRequest(
                "Usuario Modificado",
                "Director",
                "+591 71111111",
                "https://cdn.test/nuevo-avatar.jpg"
        );

        UsuarioPerfilResponse mockResponse = new UsuarioPerfilResponse(
                usuarioId,
                "Usuario Modificado",
                "usuario@test.com",
                "Director",
                "+591 71111111",
                "https://cdn.test/nuevo-avatar.jpg",
                "ROLE_ADMIN_EMPRESA",
                tenantId,
                "Empresa Test"
        );

        when(usuarioPerfilService.actualizarPerfil(usuarioId, request)).thenReturn(mockResponse);

        ResponseEntity<UsuarioPerfilResponse> response = usuarioPerfilController.actualizarPerfil(usuarioAuth, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().nombreCompleto()).isEqualTo("Usuario Modificado");
        verify(usuarioPerfilService).actualizarPerfil(usuarioId, request);
    }

    @Test
    @DisplayName("POST /api/v1/usuarios/me/cambiar-password ejecuta el cambio y retorna 200 OK")
    void cambiarPassword_exitoso() {
        CambiarPasswordRequest request = new CambiarPasswordRequest(
                "PasswordActual123",
                "PasswordNuevo456"
        );

        doNothing().when(usuarioPerfilService).cambiarPassword(usuarioId, request);

        ResponseEntity<Map<String, String>> response = usuarioPerfilController.cambiarPassword(usuarioAuth, request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("mensaje")).isEqualTo("Contraseña actualizada exitosamente");
        verify(usuarioPerfilService).cambiarPassword(usuarioId, request);
    }
}
