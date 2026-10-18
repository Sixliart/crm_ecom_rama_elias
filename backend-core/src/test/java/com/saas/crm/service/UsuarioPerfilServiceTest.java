package com.saas.crm.service;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.CambiarPasswordRequest;
import com.saas.crm.dto.usuario.UsuarioPerfilResponse;
import com.saas.crm.dto.usuario.UsuarioPerfilUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioPerfilServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private UsuarioPerfilService usuarioPerfilService;

    private UUID usuarioId;
    private UUID tenantId;
    private Usuario usuario;
    private Tenant tenant;
    private Rol rol;

    @BeforeEach
    void setUp() {
        usuarioId = UUID.randomUUID();
        tenantId = UUID.randomUUID();

        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombreComercial("Empresa Alpha");

        rol = new Rol();
        rol.setId(2);
        rol.setNombre("ROLE_ADMIN_EMPRESA");

        usuario = new Usuario();
        usuario.setId(usuarioId);
        usuario.setNombreCompleto("Juan Perez");
        usuario.setEmail("juan@empresa.com");
        usuario.setPasswordHash("$2a$10$hashedPasswordViejo");
        usuario.setCargo("Gerente General");
        usuario.setTelefono("+591 70012345");
        usuario.setAvatarUrl("https://cdn.test/avatar.jpg");
        usuario.setTenant(tenant);
        usuario.setRol(rol);
        usuario.setActivo(true);
    }

    @Test
    @DisplayName("obtenerPerfil retorna el DTO UsuarioPerfilResponse con los datos correctos")
    void obtenerPerfil_exitoso() {
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));

        UsuarioPerfilResponse response = usuarioPerfilService.obtenerPerfil(usuarioId);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(usuarioId);
        assertThat(response.nombreCompleto()).isEqualTo("Juan Perez");
        assertThat(response.email()).isEqualTo("juan@empresa.com");
        assertThat(response.cargo()).isEqualTo("Gerente General");
        assertThat(response.telefono()).isEqualTo("+591 70012345");
        assertThat(response.avatarUrl()).isEqualTo("https://cdn.test/avatar.jpg");
        assertThat(response.rol()).isEqualTo("ROLE_ADMIN_EMPRESA");
        assertThat(response.tenantId()).isEqualTo(tenantId);
        assertThat(response.tenantNombre()).isEqualTo("Empresa Alpha");

        verify(usuarioRepository).findById(usuarioId);
    }

    @Test
    @DisplayName("obtenerPerfil con usuario inexistente lanza ResourceNotFoundException")
    void obtenerPerfil_usuarioNoExiste_lanzaResourceNotFoundException() {
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioPerfilService.obtenerPerfil(usuarioId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Usuario no encontrado con ID");
    }

    @Test
    @DisplayName("actualizarPerfil actualiza campos, persiste y registra evento en AuditoriaService")
    void actualizarPerfil_exitoso() {
        UsuarioPerfilUpdateRequest request = new UsuarioPerfilUpdateRequest(
                "Juan C. Perez",
                "CEO & Founder",
                "+591 71112233",
                "https://cdn.test/avatar2.jpg"
        );

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioPerfilResponse response = usuarioPerfilService.actualizarPerfil(usuarioId, request);

        assertThat(response).isNotNull();
        assertThat(response.nombreCompleto()).isEqualTo("Juan C. Perez");
        assertThat(response.cargo()).isEqualTo("CEO & Founder");
        assertThat(response.telefono()).isEqualTo("+591 71112233");
        assertThat(response.avatarUrl()).isEqualTo("https://cdn.test/avatar2.jpg");

        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrarEvento(
                eq(tenantId),
                eq(usuarioId),
                eq("ACTUALIZAR_PERFIL"),
                eq("USUARIOS"),
                contains("juan@empresa.com"),
                isNull()
        );
    }

    @Test
    @DisplayName("cambiarPassword encripta nueva clave y registra evento cuando la clave actual coincide")
    void cambiarPassword_exitoso() {
        CambiarPasswordRequest request = new CambiarPasswordRequest(
                "PasswordViejo123",
                "PasswordNuevo456"
        );

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("PasswordViejo123", usuario.getPasswordHash())).thenReturn(true);
        when(passwordEncoder.encode("PasswordNuevo456")).thenReturn("$2a$10$hashedPasswordNuevo");

        usuarioPerfilService.cambiarPassword(usuarioId, request);

        assertThat(usuario.getPasswordHash()).isEqualTo("$2a$10$hashedPasswordNuevo");
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrarEvento(
                eq(tenantId),
                eq(usuarioId),
                eq("CAMBIO_PASSWORD"),
                eq("SEGURIDAD"),
                contains("juan@empresa.com"),
                isNull()
        );
    }

    @Test
    @DisplayName("cambiarPassword lanza BadRequestException si la contraseña actual no coincide")
    void cambiarPassword_passwordActualIncorrecta_lanzaBadRequestException() {
        CambiarPasswordRequest request = new CambiarPasswordRequest(
                "PasswordErroneo",
                "PasswordNuevo456"
        );

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("PasswordErroneo", usuario.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> usuarioPerfilService.cambiarPassword(usuarioId, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("La contraseña actual es incorrecta");

        verify(usuarioRepository, never()).save(any());
        verify(auditoriaService, never()).registrarEvento(any(), any(), any(), any(), any(), any());
    }
}
