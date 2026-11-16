package com.saas.crm.service;

import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.dto.saas.PlanSaaSDTO;
import com.saas.crm.dto.saas.PlanSaaSSaveRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Servicio de negocio para la gestión completa y CRUD de planes comerciales SaaS.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlanSaaSService {

    private final PlanSaaSRepository planSaaSRepository;
    private final TenantRepository tenantRepository;

    /**
     * Retorna todos los planes registrados con su métrica de empresas suscritas.
     */
    @Transactional(readOnly = true)
    public List<PlanSaaSDTO> listarPlanes() {
        return planSaaSRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    /**
     * Retorna únicamente los planes activos (para onboarding y selectores comerciales).
     */
    @Transactional(readOnly = true)
    public List<PlanSaaSDTO> listarPlanesActivos() {
        return planSaaSRepository.findByActivoTrue()
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    /**
     * Crea un nuevo plan comercial SaaS.
     */
    @Transactional
    public PlanSaaSDTO crearPlan(PlanSaaSSaveRequest request) {
        PlanSaaS plan = new PlanSaaS();
        plan.setNombre(request.nombre().trim());
        plan.setPrecioMensual(request.precioMensual());
        plan.setLimiteUsuarios(request.limiteUsuarios());
        plan.setLimiteProductos(request.limiteProductos());
        plan.setLimiteSucursales(request.limiteSucursales() != null ? request.limiteSucursales() : 1);
        plan.setLimiteConsultasIa(request.limiteConsultasIa() != null ? request.limiteConsultasIa() : 500);
        plan.setActivo(request.activo() != null ? request.activo() : true);

        PlanSaaS guardado = planSaaSRepository.save(plan);
        log.info("Plan SaaS creado exitosamente con ID {}: {}", guardado.getId(), guardado.getNombre());
        return mapToDTO(guardado);
    }

    /**
     * Actualiza un plan existente y sus cuotas comerciales.
     */
    @Transactional
    public PlanSaaSDTO actualizarPlan(Integer id, PlanSaaSSaveRequest request) {
        PlanSaaS plan = planSaaSRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan SaaS no encontrado con ID: " + id));

        plan.setNombre(request.nombre().trim());
        plan.setPrecioMensual(request.precioMensual());
        plan.setLimiteUsuarios(request.limiteUsuarios());
        plan.setLimiteProductos(request.limiteProductos());
        if (request.limiteSucursales() != null) {
            plan.setLimiteSucursales(request.limiteSucursales());
        }
        if (request.limiteConsultasIa() != null) {
            plan.setLimiteConsultasIa(request.limiteConsultasIa());
        }
        if (request.activo() != null) {
            plan.setActivo(request.activo());
        }

        PlanSaaS actualizado = planSaaSRepository.save(plan);
        log.info("Plan SaaS actualizado con ID {}: {}", actualizado.getId(), actualizado.getNombre());
        return mapToDTO(actualizado);
    }

    /**
     * Alterna el estado activo/inactivo de un plan.
     */
    @Transactional
    public PlanSaaSDTO toggleActivo(Integer id) {
        PlanSaaS plan = planSaaSRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan SaaS no encontrado con ID: " + id));
        plan.setActivo(!Boolean.TRUE.equals(plan.getActivo()));
        return mapToDTO(planSaaSRepository.save(plan));
    }

    /**
     * Elimina un plan si no tiene tenants asociados, o lo desactiva si ya tiene historial.
     */
    @Transactional
    public void eliminarPlan(Integer id) {
        PlanSaaS plan = planSaaSRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan SaaS no encontrado con ID: " + id));

        long tenantsCount = tenantRepository.countByPlanSaaSId(id);
        if (tenantsCount > 0) {
            // Soft delete desactivando para proteger integridad referencial histórica
            plan.setActivo(false);
            planSaaSRepository.save(plan);
            log.info("Plan ID {} tiene {} empresas asociadas. Desactivado lógicamente.", id, tenantsCount);
        } else {
            planSaaSRepository.delete(plan);
            log.info("Plan ID {} eliminado físicamente.", id);
        }
    }

    private PlanSaaSDTO mapToDTO(PlanSaaS plan) {
        long count = tenantRepository.countByPlanSaaSId(plan.getId());
        return new PlanSaaSDTO(
                plan.getId(),
                plan.getNombre(),
                plan.getPrecioMensual(),
                plan.getLimiteUsuarios(),
                plan.getLimiteProductos(),
                plan.getLimiteSucursales() != null ? plan.getLimiteSucursales() : 1,
                plan.getLimiteConsultasIa() != null ? plan.getLimiteConsultasIa() : 500,
                plan.getActivo(),
                count
        );
    }
}
