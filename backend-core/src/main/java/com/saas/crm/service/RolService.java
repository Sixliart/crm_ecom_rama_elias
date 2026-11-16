package com.saas.crm.service;

import com.saas.crm.domain.entity.Permiso;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.RolPermiso;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.rol.PermisoResponse;
import com.saas.crm.dto.rol.RolCreateRequest;
import com.saas.crm.dto.rol.RolResponse;
import com.saas.crm.repository.PermisoRepository;
import com.saas.crm.repository.RolPermisoRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RolService {

    public static final Set<String> ROLES_GLOBALES_OPERATIVOS = Set.of(
            "ROLE_ADMIN_EMPRESA",
            "ROLE_VENDEDOR",
            "ROLE_CAJERO"
    );

    public static final Set<String> ROLES_EXCLUIDOS = Set.of(
            "ROLE_SUPER_ADMIN",
            "ROLE_CLIENTE"
    );

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final RolPermisoRepository rolPermisoRepository;
    private final TenantRepository tenantRepository;

    @Transactional(readOnly = true)
    public List<RolResponse> listarRolesPorTenant(UUID tenantId) {
        if (tenantId == null) {
            return rolRepository.findAll().stream()
                    .map(this::mapToResponse)
                    .collect(Collectors.toList());
        }

        // Obtener roles dinámicos del tenant (tenant_id = tenantId)
        List<Rol> rolesTenant = rolRepository.findByTenantId(tenantId);
        
        // Obtener roles globales operativos para el tenant (tenant_id IS NULL)
        // Excluir explícitamente: 'ROLE_SUPER_ADMIN' y 'ROLE_CLIENTE'
        // Solo deben devolverse: 'ROLE_ADMIN_EMPRESA', 'ROLE_VENDEDOR', 'ROLE_CAJERO'
        List<Rol> rolesGlobales = rolRepository.findByTenantIdIsNull().stream()
                .filter(r -> ROLES_GLOBALES_OPERATIVOS.contains(r.getNombre()) && !ROLES_EXCLUIDOS.contains(r.getNombre()))
                .toList();
        
        // Combinar roles dinámicos del tenant + roles globales operativos
        List<Rol> rolesCombinados = new ArrayList<>();
        if (rolesTenant != null) {
            rolesCombinados.addAll(rolesTenant.stream()
                    .filter(r -> !ROLES_EXCLUIDOS.contains(r.getNombre()))
                    .toList());
        }
        rolesCombinados.addAll(rolesGlobales);
        
        return rolesCombinados.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Auditable(modulo = "ROLES", accion = "CREAR_ROL", descripcion = "Creación de rol")
    @Transactional
    public RolResponse crearRol(UUID tenantId, RolCreateRequest request) {
        // No permitir usar nombres reservados del sistema
        if (ROLES_EXCLUIDOS.contains(request.nombre()) || ROLES_GLOBALES_OPERATIVOS.contains(request.nombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "No se permite utilizar el nombre de rol reservado '" + request.nombre() + "'.");
        }

        // Verificar si ya existe un rol con el mismo nombre en el tenant
        rolRepository.findByTenantIdAndNombre(tenantId, request.nombre())
                .ifPresent(r -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                            "Ya existe un rol con el nombre '" + request.nombre() + "' en tu tenant.");
                });

        // Obtener el tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // Crear el rol con el tenant asignado (ID autogenerado por IDENTITY)
        Rol rol = new Rol();
        rol.setNombre(request.nombre());
        rol.setTenant(tenant);

        // Resolver y asociar permisos a la colección de la entidad
        Set<Permiso> nuevosPermisos = resolverPermisos(request);
        for (Permiso permiso : nuevosPermisos) {
            RolPermiso rolPermiso = new RolPermiso();
            rolPermiso.setRol(rol);
            rolPermiso.setPermiso(permiso);
            rol.getRolPermisos().add(rolPermiso);
        }

        rol = rolRepository.save(rol);
        return mapToResponse(rol);
    }

    @Transactional(readOnly = true)
    public RolResponse obtenerRol(Integer rolId, UUID tenantId) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Excluir roles de plataforma o cliente no pertinentes al tenant
        if (ROLES_EXCLUIDOS.contains(rol.getNombre())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        // Verificar que el rol pertenezca al tenant o sea global operativo
        if (rol.getTenant() != null && !rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        if (rol.getTenant() == null && !ROLES_GLOBALES_OPERATIVOS.contains(rol.getNombre())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        return mapToResponse(rol);
    }

    @Auditable(modulo = "ROLES", accion = "ACTUALIZAR_ROL", descripcion = "Actualización de rol y permisos")
    @Transactional
    public RolResponse actualizarRol(Integer rolId, UUID tenantId, RolCreateRequest request) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Verificar que el rol pertenezca al tenant (los roles globales del sistema son de solo lectura)
        if (rol.getTenant() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "Los roles globales del sistema son de solo lectura");
        }

        if (!rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        // No permitir usar nombres reservados del sistema
        if (ROLES_EXCLUIDOS.contains(request.nombre()) || ROLES_GLOBALES_OPERATIVOS.contains(request.nombre())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "No se permite utilizar el nombre de rol reservado '" + request.nombre() + "'.");
        }

        // Verificar si el nuevo nombre ya existe en otro rol del mismo tenant
        rolRepository.findByTenantIdAndNombre(tenantId, request.nombre())
                .ifPresent(r -> {
                    if (!r.getId().equals(rolId)) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                                "Ya existe un rol con el nombre '" + request.nombre() + "' en tu tenant.");
                    }
                });

        // Actualizar nombre
        rol.setNombre(request.nombre());

        // Sincronizar la colección rolPermisos
        rol.getRolPermisos().clear();

        Set<Permiso> nuevosPermisos = resolverPermisos(request);
        for (Permiso permiso : nuevosPermisos) {
            RolPermiso rolPermiso = new RolPermiso();
            rolPermiso.setRol(rol);
            rolPermiso.setPermiso(permiso);
            rol.getRolPermisos().add(rolPermiso);
        }

        rol = rolRepository.save(rol);
        return mapToResponse(rol);
    }

    @Auditable(modulo = "ROLES", accion = "ELIMINAR_ROL", descripcion = "Eliminación de rol")
    @Transactional
    public void eliminarRol(Integer rolId, UUID tenantId) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // No se pueden eliminar roles globales
        if (rol.getTenant() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "Los roles globales del sistema son de solo lectura");
        }

        if (!rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        rolRepository.delete(rol);
    }

    private Set<Permiso> resolverPermisos(RolCreateRequest request) {
        Set<Permiso> nuevosPermisos = new LinkedHashSet<>();
        
        // Resolver por IDs si vienen especificados
        if (request.permisoIds() != null && !request.permisoIds().isEmpty()) {
            for (Integer permisoId : request.permisoIds()) {
                Permiso permiso = permisoRepository.findById(permisoId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                                "Permiso no encontrado con ID: " + permisoId));
                nuevosPermisos.add(permiso);
            }
        }

        // Resolver por códigos si vienen especificados
        if (request.permisos() != null && !request.permisos().isEmpty()) {
            for (String codigoPermiso : request.permisos()) {
                Permiso permiso = permisoRepository.findByCodigo(codigoPermiso)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                                "Permiso no encontrado: " + codigoPermiso));
                nuevosPermisos.add(permiso);
            }
        }

        return nuevosPermisos;
    }

    private RolResponse mapToResponse(Rol rol) {
        List<PermisoResponse> permisos;
        if (rol.getRolPermisos() != null && !rol.getRolPermisos().isEmpty()) {
            permisos = rol.getRolPermisos().stream()
                    .map(rp -> new PermisoResponse(
                            rp.getPermiso().getId(),
                            rp.getPermiso().getCodigo(),
                            rp.getPermiso().getNombre(),
                            rp.getPermiso().getDescripcion(),
                            rp.getPermiso().getModulo(),
                            rp.getPermiso().getAccion()
                    ))
                    .collect(Collectors.toList());
        } else {
            permisos = rolPermisoRepository.findByRolId(rol.getId()).stream()
                    .map(rp -> new PermisoResponse(
                            rp.getPermiso().getId(),
                            rp.getPermiso().getCodigo(),
                            rp.getPermiso().getNombre(),
                            rp.getPermiso().getDescripcion(),
                            rp.getPermiso().getModulo(),
                            rp.getPermiso().getAccion()
                    ))
                    .collect(Collectors.toList());
        }

        return new RolResponse(
                rol.getId(),
                rol.getNombre(),
                rol.getTenant() != null ? rol.getTenant().getId() : null,
                permisos,
                rol.getTenant() == null // esGlobal si tenant es null
        );
    }
}
