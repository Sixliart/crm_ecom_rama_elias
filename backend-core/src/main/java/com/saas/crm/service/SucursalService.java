package com.saas.crm.service;

import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Sucursal;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.inventario.SucursalCreateRequest;
import com.saas.crm.dto.inventario.SucursalResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.SucursalRepository;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión de sucursales del tenant.
 *
 * <p>Todas las operaciones están estrictamente acotadas al {@code tenantId}
 * extraído del principal de seguridad, garantizando el aislamiento multi-tenant.</p>
 */
@Service
@RequiredArgsConstructor
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final TenantRepository tenantRepository;

    // ─── Listar Sucursales ────────────────────────────────────────────────────

    /**
     * Devuelve todas las sucursales del tenant, ordenadas por nombre.
     *
     * @param tenantId UUID del tenant autenticado
     * @return lista de {@link SucursalResponse}
     */
    @Transactional(readOnly = true)
    public List<SucursalResponse> listarSucursales(UUID tenantId) {
        return sucursalRepository.findByTenantIdOrderByNombreAsc(tenantId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ─── Registrar Sucursal ───────────────────────────────────────────────────

    /**
     * Registra una nueva sucursal para el tenant autenticado.
     *
     * @param tenantId UUID del tenant
     * @param request  payload con los datos de la sucursal
     * @return {@link SucursalResponse} con la sucursal persistida
     */
    @Auditable(modulo = "INVENTARIO", accion = "GESTION_SUCURSAL", descripcion = "Registro de nueva sucursal")
    @Transactional
    public SucursalResponse registrarSucursal(UUID tenantId, SucursalCreateRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // ── Candado SaaS: límite de sucursales según plan ──────────────────────
        PlanSaaS plan = tenant.getPlanSaaS();
        int limiteSucursales = 1;
        if (plan != null) {
            if (plan.getLimiteSucursales() != null) {
                limiteSucursales = plan.getLimiteSucursales();
            } else if ("Business".equalsIgnoreCase(plan.getNombre())) {
                limiteSucursales = -1;
            }
        }

        if (limiteSucursales != -1) {
            long sucursalesActivas = sucursalRepository.countByTenantIdAndActivoTrue(tenantId);
            if (sucursalesActivas >= limiteSucursales) {
                throw new BadRequestException(
                        "Has alcanzado el límite de " + limiteSucursales + " almacenes/sucursales permitidas por tu plan actual. " +
                        "Actualiza tu suscripción SaaS para habilitar más puntos de venta.");
            }
        }
        // ──────────────────────────────────────────────────────────────────────

        Sucursal sucursal = new Sucursal();
        sucursal.setTenant(tenant);
        sucursal.setNombre(request.nombre());
        sucursal.setDireccion(request.direccion());
        sucursal.setTelefono(request.telefono());
        sucursal.setActivo(true);

        Sucursal saved = sucursalRepository.save(sucursal);
        return toResponse(saved);
    }

    // ─── Actualizar Sucursal ──────────────────────────────────────────────────

    /**
     * Actualiza los datos descriptivos de una sucursal existente.
     *
     * @param tenantId UUID del tenant
     * @param id       ID de la sucursal
     * @param request  payload con los nuevos datos
     * @return {@link SucursalResponse} actualizada
     */
    @Auditable(modulo = "INVENTARIO", accion = "GESTION_SUCURSAL", descripcion = "Actualización de sucursal")
    @Transactional
    public SucursalResponse actualizarSucursal(UUID tenantId, Integer id, com.saas.crm.dto.inventario.SucursalUpdateRequest request) {
        Sucursal sucursal = sucursalRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada."));

        sucursal.setNombre(request.nombre());
        sucursal.setDireccion(request.direccion());
        sucursal.setTelefono(request.telefono());

        return toResponse(sucursalRepository.save(sucursal));
    }

    // ─── Toggle Activo Sucursal ───────────────────────────────────────────────

    /**
     * Alterna el estado activo/inactivo de una sucursal.
     *
     * @param tenantId UUID del tenant
     * @param id       ID de la sucursal
     * @return {@link SucursalResponse} con el nuevo estado
     */
    @Auditable(modulo = "INVENTARIO", accion = "GESTION_SUCURSAL", descripcion = "Cambio de estado activo de sucursal")
    @Transactional
    public SucursalResponse toggleActivoSucursal(UUID tenantId, Integer id) {
        Sucursal sucursal = sucursalRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal no encontrada."));

        sucursal.setActivo(!sucursal.getActivo());
        return toResponse(sucursalRepository.save(sucursal));
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private SucursalResponse toResponse(Sucursal s) {
        return new SucursalResponse(
                s.getId(),
                s.getTenant().getId(),
                s.getNombre(),
                s.getDireccion(),
                s.getTelefono(),
                s.getActivo(),
                s.getCreatedAt(),
                s.getUpdatedAt()
        );
    }
}
