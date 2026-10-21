package com.saas.crm.controller.admin;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.rol.PermisoResponse;
import com.saas.crm.dto.rol.RolCreateRequest;
import com.saas.crm.dto.rol.RolResponse;
import com.saas.crm.repository.PermisoRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.service.RolService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin/roles")
@PreAuthorize("hasRole('ADMIN_EMPRESA')")
@RequiredArgsConstructor
public class RolController {

    private final RolService rolService;
    private final TenantRepository tenantRepository;
    private final PermisoRepository permisoRepository;

    @GetMapping
    public List<RolResponse> listarRoles(@AuthenticationPrincipal Usuario usuarioAuth) {
        return rolService.listarRolesPorTenant(usuarioAuth.getTenant().getId());
    }

    @GetMapping("/permisos")
    public List<PermisoResponse> listarPermisosDisponibles() {
        return permisoRepository.findAll().stream()
                .map(p -> new PermisoResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getDescripcion(), p.getModulo(), p.getAccion()))
                .collect(Collectors.toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RolResponse crearRol(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @Valid @RequestBody RolCreateRequest request) {
        // Asignar el tenant al rol
        Tenant tenant = tenantRepository.findById(usuarioAuth.getTenant().getId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Tenant no encontrado"));
        
        // El servicio necesita el tenantId, pero no tiene acceso al entity directamente
        // Modificaremos el servicio para aceptar el tenant entity o pasamos el ID
        // Por ahora, pasamos el ID directamente
        return rolService.crearRol(usuarioAuth.getTenant().getId(), request);
    }

    @GetMapping("/{id}")
    public RolResponse obtenerRol(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable Integer id) {
        return rolService.obtenerRol(id, usuarioAuth.getTenant().getId());
    }

    @PutMapping("/{id}")
    public RolResponse actualizarRol(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable Integer id,
            @Valid @RequestBody RolCreateRequest request) {
        return rolService.actualizarRol(id, usuarioAuth.getTenant().getId(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarRol(
            @AuthenticationPrincipal Usuario usuarioAuth,
            @PathVariable Integer id) {
        rolService.eliminarRol(id, usuarioAuth.getTenant().getId());
    }
}
