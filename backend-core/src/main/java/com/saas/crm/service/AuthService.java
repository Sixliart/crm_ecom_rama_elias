package com.saas.crm.service;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.auth.AuthResponse;
import com.saas.crm.dto.auth.LoginRequest;
import com.saas.crm.dto.usuario.CambiarPasswordRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.RolPermisoRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.JwtService;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Servicio encargado de la autenticación de usuarios y gestión de credenciales.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RolPermisoRepository rolPermisoRepository;

    /**
     * Autentica las credenciales de un usuario y genera su token JWT.
     * Interceptado por AOP para auditoría bajo módulo AUTH y acción INICIO_SESION.
     *
     * @param request credenciales de inicio de sesión
     * @return {@link AuthResponse} con token y datos de usuario
     */
    @Auditable(modulo = "AUTH", accion = "INICIO_SESION", descripcion = "Inicio de sesión de usuario")
    public AuthResponse login(LoginRequest request) {
        Usuario usuario = usuarioRepository
                .findByEmail(request.email())
                .orElse(null);

        if (usuario == null
                || !passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }

        if (Boolean.FALSE.equals(usuario.getEmailVerificado())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu cuenta requiere verificación de correo electrónico. Por favor revisa tu bandeja en Mailtrap para activar tu acceso.");
        }

        if (!usuario.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu cuenta se encuentra inactiva. Contacta al soporte del sistema.");
        }

        UUID tenantId = usuario.getTenant() != null ? usuario.getTenant().getId() : null;
        String nombreTenant = usuario.getTenant() != null ? usuario.getTenant().getNombreComercial() : null;

        List<String> permisos = rolPermisoRepository.findByRolId(usuario.getRol().getId()).stream()
                .map(rp -> rp.getPermiso().getCodigo())
                .collect(Collectors.toList());

        String token = jwtService.generateToken(
                usuario.getEmail(),
                usuario.getRol().getNombre(),
                tenantId
        );

        return new AuthResponse(
                token,
                usuario.getEmail(),
                usuario.getRol().getNombre(),
                tenantId,
                nombreTenant,
                usuario.getNombreCompleto(),
                usuario.getAvatarUrl(),
                permisos
        );
    }

    /**
     * Cambio de contraseña de usuario validando la clave actual.
     * Interceptado por AOP para auditoría bajo módulo AUTH y acción CAMBIO_PASSWORD.
     *
     * @param usuarioId identificador del usuario
     * @param request credenciales actual y nueva
     */
    @Auditable(modulo = "AUTH", accion = "CAMBIO_PASSWORD", descripcion = "Cambio de contraseña")
    @Transactional
    public void cambiarPassword(UUID usuarioId, CambiarPasswordRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

        if (!passwordEncoder.matches(request.passwordActual(), usuario.getPasswordHash())) {
            throw new BadRequestException("La contraseña actual es incorrecta");
        }

        usuario.setPasswordHash(passwordEncoder.encode(request.passwordNueva()));
        usuarioRepository.save(usuario);
        log.info("Contraseña actualizada exitosamente para usuarioId={}", usuarioId);
    }
}

