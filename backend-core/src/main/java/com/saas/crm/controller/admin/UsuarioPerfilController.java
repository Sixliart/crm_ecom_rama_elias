package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.CambiarPasswordRequest;
import com.saas.crm.dto.usuario.UsuarioPerfilResponse;
import com.saas.crm.dto.usuario.UsuarioPerfilUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.service.UsuarioPerfilService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controlador REST para la gestión del perfil del usuario autenticado.
 */
@RestController
@RequestMapping("/api/v1/usuarios/me")
@RequiredArgsConstructor
public class UsuarioPerfilController {

    private final UsuarioPerfilService usuarioPerfilService;

    /**
     * Obtiene el perfil completo del usuario autenticado.
     *
     * @param usuario usuario autenticado vía JWT
     * @return {@link UsuarioPerfilResponse} con datos personales y del tenant
     */
    @GetMapping
    public ResponseEntity<UsuarioPerfilResponse> obtenerPerfil(
            @AuthenticationPrincipal Usuario usuario) {
        validarUsuarioAutenticado(usuario);
        return ResponseEntity.ok(usuarioPerfilService.obtenerPerfil(usuario.getId()));
    }

    /**
     * Actualiza la información personal del usuario autenticado.
     *
     * @param usuario usuario autenticado vía JWT
     * @param request datos actualizados del perfil
     * @param httpRequest petición HTTP para extracción de IP de auditoría
     * @return perfil actualizado en formato {@link UsuarioPerfilResponse}
     */
    @PutMapping
    public ResponseEntity<UsuarioPerfilResponse> actualizarPerfil(
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody UsuarioPerfilUpdateRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        validarUsuarioAutenticado(usuario);
        String ip = com.saas.crm.service.AuditoriaService.extraerIpCliente(httpRequest);
        return ResponseEntity.ok(usuarioPerfilService.actualizarPerfil(usuario.getId(), request, ip));
    }

    /** Sobrecarga para compatibilidad directa de pruebas y llamadas internas */
    public ResponseEntity<UsuarioPerfilResponse> actualizarPerfil(
            Usuario usuario,
            UsuarioPerfilUpdateRequest request) {
        validarUsuarioAutenticado(usuario);
        return ResponseEntity.ok(usuarioPerfilService.actualizarPerfil(usuario.getId(), request));
    }

    /**
     * Permite al usuario autenticado cambiar su contraseña validando la contraseña actual.
     *
     * @param usuario usuario autenticado vía JWT
     * @param request contraseña actual y nueva
     * @param httpRequest petición HTTP para extracción de IP de auditoría
     * @return confirmación de cambio exitoso
     */
    @PostMapping("/cambiar-password")
    public ResponseEntity<Map<String, String>> cambiarPassword(
            @AuthenticationPrincipal Usuario usuario,
            @Valid @RequestBody CambiarPasswordRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest) {
        validarUsuarioAutenticado(usuario);
        String ip = com.saas.crm.service.AuditoriaService.extraerIpCliente(httpRequest);
        usuarioPerfilService.cambiarPassword(usuario.getId(), request, ip);
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada exitosamente"));
    }

    /** Sobrecarga para compatibilidad directa de pruebas y llamadas internas */
    public ResponseEntity<Map<String, String>> cambiarPassword(
            Usuario usuario,
            CambiarPasswordRequest request) {
        validarUsuarioAutenticado(usuario);
        usuarioPerfilService.cambiarPassword(usuario.getId(), request);
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada exitosamente"));
    }

    private void validarUsuarioAutenticado(Usuario usuario) {
        if (usuario == null || usuario.getId() == null) {
            throw new BadRequestException("No se encontró una sesión de usuario autenticada.");
        }
    }
}
