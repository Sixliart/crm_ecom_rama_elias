package com.saas.crm.service;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.CambiarPasswordRequest;
import com.saas.crm.dto.usuario.UsuarioPerfilResponse;
import com.saas.crm.dto.usuario.UsuarioPerfilUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Servicio encargado de la gestión del perfil de usuario y cambio seguro de credenciales.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioPerfilService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    /**
     * Obtiene los datos del perfil del usuario indicado.
     *
     * @param usuarioId identificador del usuario
     * @return {@link UsuarioPerfilResponse} con la información del perfil
     */
    @Transactional(readOnly = true)
    public UsuarioPerfilResponse obtenerPerfil(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));
        return UsuarioPerfilResponse.fromEntity(usuario);
    }

    /**
     * Actualiza la información personal del usuario (nombre, cargo, teléfono, avatar)
     * y registra el evento en la bitácora de auditoría.
     *
     * @param usuarioId identificador del usuario
     * @param request   datos actualizados del perfil
     * @return perfil actualizado en formato {@link UsuarioPerfilResponse}
     */
    @Transactional
    public UsuarioPerfilResponse actualizarPerfil(UUID usuarioId, UsuarioPerfilUpdateRequest request) {
        return actualizarPerfil(usuarioId, request, null);
    }

    /**
     * Actualiza la información personal del usuario (nombre, cargo, teléfono, avatar)
     * registrando el evento en la bitácora de auditoría con la IP real del cliente.
     *
     * @param usuarioId identificador del usuario
     * @param request   datos actualizados del perfil
     * @param ipOrigen  dirección IP del cliente
     * @return perfil actualizado en formato {@link UsuarioPerfilResponse}
     */
    @Transactional
    public UsuarioPerfilResponse actualizarPerfil(UUID usuarioId, UsuarioPerfilUpdateRequest request, String ipOrigen) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

        usuario.setNombreCompleto(request.nombreCompleto());
        usuario.setCargo(request.cargo());
        usuario.setTelefono(request.telefono());
        usuario.setAvatarUrl(request.avatarUrl());

        Usuario guardado = usuarioRepository.save(usuario);

        UUID tenantId = guardado.getTenant() != null ? guardado.getTenant().getId() : null;
        auditoriaService.registrarEvento(
                tenantId,
                guardado.getId(),
                "ACTUALIZAR_PERFIL",
                "USUARIOS",
                "Actualización de datos del perfil de usuario: " + guardado.getEmail(),
                ipOrigen
        );

        log.info("Perfil de usuario actualizado exitosamente: [usuarioId={}] [ip={}]", usuarioId, ipOrigen);
        return UsuarioPerfilResponse.fromEntity(guardado);
    }

    /**
     * Realiza el cambio seguro de contraseña previa validación de la contraseña actual con BCrypt
     * y registra el evento en la bitácora de auditoría.
     *
     * @param usuarioId identificador del usuario
     * @param request   credenciales actual y nueva
     */
    @Auditable(modulo = "AUTH", accion = "CAMBIO_PASSWORD", descripcion = "Cambio seguro de contraseña")
    @Transactional
    public void cambiarPassword(UUID usuarioId, CambiarPasswordRequest request) {
        cambiarPassword(usuarioId, request, null);
    }

    /**
     * Realiza el cambio seguro de contraseña previa validación de la contraseña actual con BCrypt
     * y registra el evento en la bitácora de auditoría con la IP real del cliente.
     *
     * @param usuarioId identificador del usuario
     * @param request   credenciales actual y nueva
     * @param ipOrigen  dirección IP del cliente
     */
    @Transactional
    public void cambiarPassword(UUID usuarioId, CambiarPasswordRequest request, String ipOrigen) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

        if (!passwordEncoder.matches(request.passwordActual(), usuario.getPasswordHash())) {
            throw new BadRequestException("La contraseña actual es incorrecta");
        }

        usuario.setPasswordHash(passwordEncoder.encode(request.passwordNueva()));
        usuarioRepository.save(usuario);

        UUID tenantId = usuario.getTenant() != null ? usuario.getTenant().getId() : null;
        auditoriaService.registrarEvento(
                tenantId,
                usuario.getId(),
                "CAMBIO_PASSWORD",
                "SEGURIDAD",
                "Cambio seguro de contraseña para usuario: " + usuario.getEmail(),
                ipOrigen
        );

        log.info("Cambio seguro de contraseña completado: [usuarioId={}] [ip={}]", usuarioId, ipOrigen);
    }
}
