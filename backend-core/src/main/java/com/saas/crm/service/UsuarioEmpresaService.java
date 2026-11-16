package com.saas.crm.service;

import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Sucursal;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.usuario.UsuarioCreateRequest;
import com.saas.crm.dto.usuario.UsuarioResponse;
import com.saas.crm.exception.ConflictException;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.SucursalRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UsuarioEmpresaService {

    private final UsuarioRepository usuarioRepository;
    private final TenantRepository tenantRepository;
    private final RolRepository rolRepository;
    private final SucursalRepository sucursalRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarUsuariosPorTenant(UUID tenantId) {
        List<Usuario> list;
        if (tenantId == null) {
            list = usuarioRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        } else {
            list = usuarioRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        }
        return list.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorTenant(UUID tenantId) {
        return listarUsuariosPorTenant(tenantId);
    }

    @Auditable(modulo = "USUARIOS", accion = "CREAR_USUARIO", descripcion = "Creación de nuevo usuario colaborador")
    @Transactional
    public UsuarioResponse crearVendedor(UUID tenantId, UsuarioCreateRequest request) {
        if (usuarioRepository.existsByEmail(request.email())) {
            throw new ConflictException("El correo electrónico ya se encuentra registrado.");
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        validarLimiteUsuarios(tenant);

        // Validar y obtener el rol
        Rol rol = rolRepository.findById(request.rolId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Verificar que el rol pertenezca al tenant o sea global
        if (rol.getTenant() != null && !rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol seleccionado no pertenece a tu tenant.");
        }

        if (RolService.ROLES_EXCLUIDOS.contains(rol.getNombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se permite asignar el rol '" + rol.getNombre() + "' a colaboradores de la empresa.");
        }

        // Validar y obtener la sucursal si se proporcionó
        Sucursal sucursal = null;
        if (request.sucursalId() != null) {
            sucursal = sucursalRepository.findById(request.sucursalId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada."));
            
            if (!sucursal.getTenant().getId().equals(tenantId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La sucursal seleccionada no pertenece a tu tenant.");
            }
        }

        Usuario usuario = new Usuario();
        usuario.setTenant(tenant);
        usuario.setRol(rol);
        usuario.setSucursal(sucursal);
        usuario.setEmail(request.email());
        usuario.setNombreCompleto(request.nombreCompleto());
        usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        usuario.setTipoUsuario("INTERNO");
        usuario.setActivo(true);
        usuario.setCreatedAt(LocalDateTime.now());
        if (request.salario() != null) {
            usuario.setSalario(request.salario());
        }

        if (request.salario() != null) {
            usuario.setSalario(request.salario());
        }

        usuario = usuarioRepository.save(usuario);
        return mapToResponse(usuario);
    }

    @Auditable(modulo = "USUARIOS", accion = "TOGGLE_ESTADO_USUARIO", descripcion = "Cambio de estado activo de usuario")
    @Transactional
    public UsuarioResponse cambiarEstadoActivo(UUID tenantId, UUID usuarioId, Usuario usuarioAuth) {
        if (usuarioId.equals(usuarioAuth.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes desactivar tu propia cuenta de administrador.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));

        if (tenantId != null && (usuario.getTenant() == null || !usuario.getTenant().getId().equals(tenantId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado en el tenant.");
        }

        boolean nuevoEstado = !usuario.getActivo();

        if (nuevoEstado && tenantId != null) {
            Tenant tenant = tenantRepository.findById(tenantId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));
            validarLimiteUsuarios(tenant);
        }

        usuario.setActivo(nuevoEstado);
        usuario = usuarioRepository.save(usuario);
        return mapToResponse(usuario);
    }

    @Transactional
    public UsuarioResponse actualizarUsuario(UUID tenantId, UUID usuarioId, UsuarioCreateRequest request, Usuario usuarioAuth) {
        if (usuarioId.equals(usuarioAuth.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes modificar tu propia cuenta de administrador.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));

        if (tenantId != null && (usuario.getTenant() == null || !usuario.getTenant().getId().equals(tenantId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado en el tenant.");
        }

        // Validar email único si cambió
        if (!usuario.getEmail().equals(request.email()) && usuarioRepository.existsByEmail(request.email())) {
            throw new ConflictException("El correo electrónico ya se encuentra registrado.");
        }

        // Validar y obtener el rol
        Rol rol = rolRepository.findById(request.rolId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Verificar que el rol pertenezca al tenant o sea global
        if (rol.getTenant() != null && !rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol seleccionado no pertenece a tu tenant.");
        }

        if (RolService.ROLES_EXCLUIDOS.contains(rol.getNombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se permite asignar el rol '" + rol.getNombre() + "' a colaboradores de la empresa.");
        }

        // Validar y obtener la sucursal si se proporcionó
        Sucursal sucursal = null;
        if (request.sucursalId() != null) {
            sucursal = sucursalRepository.findById(request.sucursalId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada."));
            
            if (!sucursal.getTenant().getId().equals(tenantId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La sucursal seleccionada no pertenece a tu tenant.");
            }
        }

        usuario.setRol(rol);
        usuario.setSucursal(sucursal);
        usuario.setEmail(request.email());
        usuario.setNombreCompleto(request.nombreCompleto());
        
        // Actualizar contraseña solo si se proporcionó una nueva
        if (request.password() != null && !request.password().isEmpty()) {
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        }

        if (request.salario() != null) {
            usuario.setSalario(request.salario());
        }

        usuario = usuarioRepository.save(usuario);
        return mapToResponse(usuario);
    }

    @Transactional
    public void eliminarUsuario(UUID tenantId, UUID usuarioId, Usuario usuarioAuth) {
        if (usuarioId.equals(usuarioAuth.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puedes eliminar tu propia cuenta de administrador.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));

        if (tenantId != null && (usuario.getTenant() == null || !usuario.getTenant().getId().equals(tenantId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado en el tenant.");
        }
        
        usuarioRepository.delete(usuario);
    }

    private void validarLimiteUsuarios(Tenant tenant) {
        if (tenant.getPlanSaaS() != null) {
            long usuariosActivos = usuarioRepository.countByTenantIdAndActivoTrue(tenant.getId());
            if (usuariosActivos >= tenant.getPlanSaaS().getLimiteUsuarios()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se ha alcanzado el límite de usuarios permitidos en su plan actual (" + tenant.getPlanSaaS().getLimiteUsuarios() + ").");
            }
        }
    }

    private UsuarioResponse mapToResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getTenant() != null ? usuario.getTenant().getId() : null,
                usuario.getNombreCompleto(),
                usuario.getEmail(),
                usuario.getRol().getNombre(),
                usuario.getRol().getId(),
                usuario.getAvatarUrl(),
                usuario.getActivo(),
                usuario.getCreatedAt(),
                usuario.getSucursal() != null ? usuario.getSucursal().getNombre() : null,
                usuario.getSucursal() != null ? usuario.getSucursal().getId() : null,
                usuario.getSalario()
        );
    }
}
