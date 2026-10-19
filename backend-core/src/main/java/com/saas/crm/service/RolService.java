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
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final RolPermisoRepository rolPermisoRepository;
    private final TenantRepository tenantRepository;

    @Transactional(readOnly = true)
    public List<RolResponse> listarRolesPorTenant(UUID tenantId) {
        // Obtener roles dinámicos del tenant
        List<Rol> rolesTenant = rolRepository.findByTenantId(tenantId);
        
        // Obtener roles globales (sugerencias como Cajero)
        List<Rol> rolesGlobales = rolRepository.findByTenantIdIsNull();
        
        // Combinar ambos
        rolesTenant.addAll(rolesGlobales);
        
        return rolesTenant.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public RolResponse crearRol(UUID tenantId, RolCreateRequest request) {
        // Verificar si ya existe un rol con el mismo nombre en el tenant
        rolRepository.findByTenantIdAndNombre(tenantId, request.nombre())
                .ifPresent(r -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                            "Ya existe un rol con el nombre '" + request.nombre() + "' en tu tenant.");
                });

        // Obtener el tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // Crear el rol con el tenant asignado
        Rol rol = new Rol();
        rol.setNombre(request.nombre());
        rol.setTenant(tenant);

        // Generar un ID único para el rol (buscar el máximo existente y sumar 1)
        List<Rol> allRoles = rolRepository.findAll();
        Integer maxId = 4; // Los roles del sistema van hasta el ID 4
        for (Rol r : allRoles) {
            if (r.getId() != null && r.getId() > maxId) {
                maxId = r.getId();
            }
        }
        rol.setId(maxId + 1);

        rol = rolRepository.save(rol);

        // Asignar permisos
        if (request.permisos() != null && !request.permisos().isEmpty()) {
            for (String codigoPermiso : request.permisos()) {
                Permiso permiso = permisoRepository.findByCodigo(codigoPermiso)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                                "Permiso no encontrado: " + codigoPermiso));
                
                RolPermiso rolPermiso = new RolPermiso();
                rolPermiso.setRol(rol);
                rolPermiso.setPermiso(permiso);
                rolPermisoRepository.save(rolPermiso);
            }
        }

        return mapToResponse(rol);
    }

    @Transactional(readOnly = true)
    public RolResponse obtenerRol(Integer rolId, UUID tenantId) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Verificar que el rol pertenezca al tenant o sea global
        if (rol.getTenant() != null && !rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        return mapToResponse(rol);
    }

    @Transactional
    public RolResponse actualizarRol(Integer rolId, UUID tenantId, RolCreateRequest request) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // Verificar que el rol pertenezca al tenant (no se pueden modificar roles globales)
        if (rol.getTenant() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "No se pueden modificar roles globales del sistema.");
        }

        if (!rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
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

        // Eliminar permisos existentes
        rolPermisoRepository.deleteByRolId(rolId);

        // Asignar nuevos permisos
        if (request.permisos() != null && !request.permisos().isEmpty()) {
            for (String codigoPermiso : request.permisos()) {
                Permiso permiso = permisoRepository.findByCodigo(codigoPermiso)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                                "Permiso no encontrado: " + codigoPermiso));
                
                RolPermiso rolPermiso = new RolPermiso();
                rolPermiso.setRol(rol);
                rolPermiso.setPermiso(permiso);
                rolPermisoRepository.save(rolPermiso);
            }
        }

        rol = rolRepository.save(rol);
        return mapToResponse(rol);
    }

    @Transactional
    public void eliminarRol(Integer rolId, UUID tenantId) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado."));

        // No se pueden eliminar roles globales
        if (rol.getTenant() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "No se pueden eliminar roles globales del sistema.");
        }

        if (!rol.getTenant().getId().equals(tenantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rol no encontrado en el tenant.");
        }

        rolRepository.delete(rol);
    }

    private RolResponse mapToResponse(Rol rol) {
        List<PermisoResponse> permisos = rolPermisoRepository.findByRolId(rol.getId()).stream()
                .map(rp -> new PermisoResponse(
                        rp.getPermiso().getId(),
                        rp.getPermiso().getCodigo(),
                        rp.getPermiso().getNombre(),
                        rp.getPermiso().getDescripcion(),
                        rp.getPermiso().getModulo(),
                        rp.getPermiso().getAccion()
                ))
                .collect(Collectors.toList());

        return new RolResponse(
                rol.getId(),
                rol.getNombre(),
                rol.getTenant() != null ? rol.getTenant().getId() : null,
                permisos,
                rol.getTenant() == null // esGlobal si tenant es null
        );
    }
}
