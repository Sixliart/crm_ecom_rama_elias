package com.saas.crm.service.campo;

import com.saas.crm.domain.entity.CampoProtegido;
import com.saas.crm.domain.entity.PermisoCampo;
import com.saas.crm.domain.entity.Rol;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.domain.enums.NivelPermisoCampo;
import com.saas.crm.dto.campo.CampoProtegidoResponse;
import com.saas.crm.dto.campo.MatrizPermisosCampoResponse;
import com.saas.crm.dto.campo.PermisoCampoItemDTO;
import com.saas.crm.dto.rol.RolResponse;
import com.saas.crm.repository.CampoProtegidoRepository;
import com.saas.crm.repository.PermisoCampoRepository;
import com.saas.crm.repository.RolRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.security.campo.AccesoDenegadoCampoException;
import com.saas.crm.service.RolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Servicio central para la gestión y evaluación de permisos a nivel de campo (Field-Level Permissions).
 *
 * <p>Mantiene una caché en memoria thread-safe por {@code tenant_id + rol_id}.
 * Cuando no existe registro explícito en la base de datos para un campo, se aplica el valor
 * predeterminado del catálogo: los campos marcados como {@code sensible = true} quedan {@code OCULTO},
 * y los no sensibles quedan {@code EDICION}. Ante usuarios con múltiples roles, se resuelve siempre
 * el nivel más permisivo.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PermisoCampoService {

    private final CampoProtegidoRepository campoProtegidoRepository;
    private final PermisoCampoRepository permisoCampoRepository;
    private final RolRepository rolRepository;
    private final TenantRepository tenantRepository;
    private final RolService rolService;

    /**
     * Caché en memoria thread-safe: clave compuesta "tenantId:rolId" -> Mapa (claveCampo -> NivelPermisoCampo).
     */
    private final Map<String, Map<String, NivelPermisoCampo>> cachePorTenantYRol = new ConcurrentHashMap<>();

    // ──────────────────────────────────────────────────────────────────────────
    // Consulta y resolución de permisos
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Obtiene el mapa completo de permisos de campo para un rol específico de un tenant,
     * consultando primero la caché y calculando con el catálogo ante filas ausentes.
     */
    @Transactional(readOnly = true)
    public Map<String, NivelPermisoCampo> obtenerPermisosPorRol(UUID tenantId, Integer rolId) {
        if (tenantId == null || rolId == null) {
            return resolverDefaultsCatalogo();
        }

        String cacheKey = construirClaveCache(tenantId, rolId);
        return cachePorTenantYRol.computeIfAbsent(cacheKey, k -> cargarPermisosDesdeBD(tenantId, rolId));
    }

    /**
     * Resuelve los permisos efectivos combinando múltiples roles. Aplica la regla del nivel más permisivo.
     */
    @Transactional(readOnly = true)
    public Map<String, NivelPermisoCampo> obtenerPermisosPorRoles(UUID tenantId, Collection<Integer> rolIds) {
        if (rolIds == null || rolIds.isEmpty()) {
            return resolverDefaultsCatalogo();
        }

        Map<String, NivelPermisoCampo> permisosCombinados = new HashMap<>();

        for (Integer rolId : rolIds) {
            Map<String, NivelPermisoCampo> permisosRol = obtenerPermisosPorRol(tenantId, rolId);
            for (Map.Entry<String, NivelPermisoCampo> entry : permisosRol.entrySet()) {
                String clave = entry.getKey();
                NivelPermisoCampo nivelActual = entry.getValue();
                permisosCombinados.merge(clave, nivelActual, NivelPermisoCampo::max);
            }
        }

        return permisosCombinados;
    }

    /**
     * Obtiene los permisos efectivos para un usuario. Si es SUPER_ADMIN, todos los campos son EDICION.
     */
    @Transactional(readOnly = true)
    public Map<String, NivelPermisoCampo> obtenerPermisosUsuario(Usuario usuario) {
        if (usuario == null) {
            return resolverDefaultsCatalogo();
        }

        // Super Admin tiene acceso total irrestricto
        if (esSuperAdmin(usuario)) {
            return resolverAccesoTotal();
        }

        UUID tenantId = usuario.getTenant() != null ? usuario.getTenant().getId() : null;
        if (tenantId == null) {
            return resolverDefaultsCatalogo();
        }

        Set<Integer> rolIds = new HashSet<>();
        if (usuario.getRol() != null && usuario.getRol().getId() != null) {
            rolIds.add(usuario.getRol().getId());
        }

        return obtenerPermisosPorRoles(tenantId, rolIds);
    }

    /**
     * Obtiene los permisos efectivos del usuario actualmente autenticado en el contexto de seguridad.
     */
    public Map<String, NivelPermisoCampo> obtenerPermisosUsuarioActual() {
        Usuario usuario = obtenerUsuarioAutenticado();
        return obtenerPermisosUsuario(usuario);
    }

    /**
     * Determina el nivel de acceso efectivo para un campo específico del usuario actual.
     */
    public NivelPermisoCampo obtenerNivelActual(String claveCampo) {
        Map<String, NivelPermisoCampo> permisos = obtenerPermisosUsuarioActual();
        NivelPermisoCampo nivel = permisos.get(claveCampo);
        if (nivel != null) {
            return nivel;
        }
        // Fallback defensivo a default del catálogo
        return resolverDefaultCampo(claveCampo);
    }

    /**
     * Verifica si el usuario actual tiene permiso de LECTURA (o EDICIÓN) sobre el campo.
     */
    public boolean tienePermisoLecturaActual(String claveCampo) {
        return obtenerNivelActual(claveCampo).permiteLectura();
    }

    /**
     * Verifica si el usuario actual tiene permiso de EDICIÓN sobre el campo.
     */
    public boolean tienePermisoEdicionActual(String claveCampo) {
        return obtenerNivelActual(claveCampo).permiteEdicion();
    }

    /**
     * Valida que el usuario actual tenga permiso de edición. Lanza HTTP 403 si no lo tiene.
     */
    public void validarPermisoEdicionActual(String claveCampo) {
        if (!tienePermisoEdicionActual(claveCampo)) {
            log.warn("Intento de modificación denegado para el campo protegido '{}' por usuario sin permiso de EDICION.", claveCampo);
            throw new AccesoDenegadoCampoException(claveCampo);
        }
    }

    /**
     * Valida que un usuario específico tenga permiso de edición. Lanza HTTP 403 si no lo tiene.
     */
    public void validarPermisoEdicion(Usuario usuario, String claveCampo) {
        Map<String, NivelPermisoCampo> permisos = obtenerPermisosUsuario(usuario);
        NivelPermisoCampo nivel = permisos.getOrDefault(claveCampo, resolverDefaultCampo(claveCampo));
        if (!nivel.permiteEdicion()) {
            throw new AccesoDenegadoCampoException(claveCampo);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Administración: Matriz y Actualización de Permisos
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Obtiene la matriz completa de roles × campos para la administración del tenant.
     */
    @Transactional(readOnly = true)
    public MatrizPermisosCampoResponse obtenerMatrizPermisos(UUID tenantId) {
        List<CampoProtegido> catalogo = campoProtegidoRepository.findAllByOrderByRecursoAscClaveAsc();
        List<RolResponse> roles = rolService.listarRolesPorTenant(tenantId);

        List<CampoProtegidoResponse> camposResponse = catalogo.stream()
                .map(c -> new CampoProtegidoResponse(c.getClave(), c.getRecurso(), c.getEtiqueta(), c.getSensible()))
                .toList();

        // Obtener asignaciones existentes en BD para el tenant
        List<PermisoCampo> asignacionesBD = permisoCampoRepository.findByTenantId(tenantId);
        Map<String, NivelPermisoCampo> asignacionesMap = asignacionesBD.stream()
                .collect(Collectors.toMap(
                        p -> p.getRol().getId() + ":" + p.getCampoProtegido().getClave(),
                        PermisoCampo::getNivel,
                        (existing, replacement) -> replacement
                ));

        List<PermisoCampoItemDTO> items = new ArrayList<>();
        for (RolResponse rol : roles) {
            for (CampoProtegido campo : catalogo) {
                String key = rol.id() + ":" + campo.getClave();
                NivelPermisoCampo nivel = asignacionesMap.get(key);
                if (nivel == null) {
                    // Default del catálogo
                    nivel = Boolean.TRUE.equals(campo.getSensible()) ? NivelPermisoCampo.OCULTO : NivelPermisoCampo.EDICION;
                }
                items.add(new PermisoCampoItemDTO(rol.id(), campo.getClave(), nivel));
            }
        }

        return new MatrizPermisosCampoResponse(camposResponse, roles, items);
    }

    /**
     * Actualiza o crea masivamente permisos de campo para un tenant. Invalida la caché del tenant.
     */
    @Transactional
    public void actualizarPermisos(UUID tenantId, List<PermisoCampoItemDTO> actualizaciones) {
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant ID es requerido");
        }
        if (actualizaciones == null || actualizaciones.isEmpty()) {
            return;
        }

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado"));

        Map<String, CampoProtegido> catalogoMap = campoProtegidoRepository.findAll().stream()
                .collect(Collectors.toMap(CampoProtegido::getClave, c -> c));

        Map<Integer, Rol> rolesMap = rolRepository.findAll().stream()
                .collect(Collectors.toMap(Rol::getId, r -> r));

        for (PermisoCampoItemDTO dto : actualizaciones) {
            CampoProtegido campo = catalogoMap.get(dto.claveCampo());
            if (campo == null) {
                log.warn("Campo protegido ignorado por no existir en el catálogo: {}", dto.claveCampo());
                continue;
            }

            Rol rol = rolesMap.get(dto.rolId());
            if (rol == null) {
                log.warn("Rol ignorado por no existir: {}", dto.rolId());
                continue;
            }

            Optional<PermisoCampo> existente = permisoCampoRepository
                    .findByTenantIdAndRolIdAndCampoProtegidoClave(tenantId, dto.rolId(), dto.claveCampo());

            if (existente.isPresent()) {
                PermisoCampo pc = existente.get();
                pc.setNivel(dto.nivel());
                permisoCampoRepository.save(pc);
            } else {
                PermisoCampo nuevo = new PermisoCampo(tenant, rol, campo, dto.nivel());
                permisoCampoRepository.save(nuevo);
            }
        }

        // Invalidar caché para este tenant
        limpiarCache(tenantId);
        log.info("Permisos de campos actualizados exitosamente para el tenant: {}", tenantId);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Gestión de Caché
    // ──────────────────────────────────────────────────────────────────────────

    public void limpiarCache(UUID tenantId) {
        if (tenantId == null) return;
        String prefix = tenantId.toString() + ":";
        cachePorTenantYRol.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public void limpiarTodoElCache() {
        cachePorTenantYRol.clear();
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Métodos auxiliares y resolución de defaults
    // ──────────────────────────────────────────────────────────────────────────

    private String construirClaveCache(UUID tenantId, Integer rolId) {
        return tenantId.toString() + ":" + rolId;
    }

    private Map<String, NivelPermisoCampo> cargarPermisosDesdeBD(UUID tenantId, Integer rolId) {
        List<CampoProtegido> catalogo = campoProtegidoRepository.findAll();
        List<PermisoCampo> filas = permisoCampoRepository.findByTenantIdAndRolId(tenantId, rolId);

        Map<String, NivelPermisoCampo> asignados = filas.stream()
                .collect(Collectors.toMap(
                        f -> f.getCampoProtegido().getClave(),
                        PermisoCampo::getNivel,
                        (existing, replacement) -> replacement
                ));

        Map<String, NivelPermisoCampo> resultado = new HashMap<>();
        for (CampoProtegido cp : catalogo) {
            NivelPermisoCampo nivel = asignados.get(cp.getClave());
            if (nivel == null) {
                // Regla del catálogo: sensibles quedan OCULTO, no sensibles quedan EDICION
                nivel = Boolean.TRUE.equals(cp.getSensible()) ? NivelPermisoCampo.OCULTO : NivelPermisoCampo.EDICION;
            }
            resultado.put(cp.getClave(), nivel);
        }
        return resultado;
    }

    private Map<String, NivelPermisoCampo> resolverDefaultsCatalogo() {
        List<CampoProtegido> catalogo = campoProtegidoRepository.findAll();
        Map<String, NivelPermisoCampo> defaults = new HashMap<>();
        for (CampoProtegido cp : catalogo) {
            defaults.put(cp.getClave(), Boolean.TRUE.equals(cp.getSensible()) ? NivelPermisoCampo.OCULTO : NivelPermisoCampo.EDICION);
        }
        return defaults;
    }

    private Map<String, NivelPermisoCampo> resolverAccesoTotal() {
        List<CampoProtegido> catalogo = campoProtegidoRepository.findAll();
        Map<String, NivelPermisoCampo> total = new HashMap<>();
        for (CampoProtegido cp : catalogo) {
            total.put(cp.getClave(), NivelPermisoCampo.EDICION);
        }
        return total;
    }

    private NivelPermisoCampo resolverDefaultCampo(String claveCampo) {
        return campoProtegidoRepository.findById(claveCampo)
                .map(c -> Boolean.TRUE.equals(c.getSensible()) ? NivelPermisoCampo.OCULTO : NivelPermisoCampo.EDICION)
                .orElse(NivelPermisoCampo.OCULTO);
    }

    private boolean esSuperAdmin(Usuario usuario) {
        if (usuario.getRol() != null && "ROLE_SUPER_ADMIN".equalsIgnoreCase(usuario.getRol().getNombre())) {
            return true;
        }
        return usuario.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority()));
    }

    private Usuario obtenerUsuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Usuario usuario) {
            return usuario;
        }
        return null;
    }
}

