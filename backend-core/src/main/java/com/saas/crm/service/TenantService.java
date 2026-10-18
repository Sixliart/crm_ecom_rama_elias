package com.saas.crm.service;

import com.saas.crm.domain.entity.PlanSaaS;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.dto.saas.TenantCreateRequest;
import com.saas.crm.dto.saas.TenantResponse;
import com.saas.crm.dto.tenant.TenantConfigResponse;
import com.saas.crm.dto.tenant.TenantConfigUpdateRequest;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.PlanSaaSRepository;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión de Tenants (empresas inquilinas).
 */
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final PlanSaaSRepository planSaaSRepository;
    private final AuditoriaService auditoriaService;

    /**
     * Lista todos los tenants registrados en la plataforma mapeados a {@link TenantResponse}.
     *
     * @return lista completa de tenants
     */
    @Transactional(readOnly = true)
    public List<TenantResponse> listarTodos() {
        return tenantRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Crea un nuevo Tenant aplicando las reglas de negocio:
     * <ol>
     *   <li>Subdominio único (HTTP 409 si ya existe).</li>
     *   <li>Plan SaaS existente y activo (HTTP 404 / HTTP 400 según el caso).</li>
     *   <li>Persiste con {@code estadoSuscripcion = "ACTIVO"} y {@code activo = true}.</li>
     * </ol>
     *
     * @param request datos de creación del tenant
     * @return {@link TenantResponse} con la información del tenant creado
     */
    @Transactional
    public TenantResponse crearTenant(TenantCreateRequest request) {

        // 1. Validar subdominio único
        if (tenantRepository.existsBySubdominio(request.subdominio())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El subdominio '%s' ya está en uso. Elige otro.".formatted(request.subdominio())
            );
        }

        // 2. Validar plan existente y activo
        PlanSaaS plan = planSaaSRepository.findById(request.planSaaSId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe un plan SaaS con id: " + request.planSaaSId()
                ));

        if (!Boolean.TRUE.equals(plan.getActivo())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El plan SaaS seleccionado no está activo."
            );
        }

        // 3. Construir y persistir la entidad
        Tenant tenant = new Tenant();
        tenant.setNombreComercial(request.nombreComercial());
        tenant.setSubdominio(request.subdominio());
        tenant.setPlanSaaS(plan);
        tenant.setEstadoSuscripcion("ACTIVO");
        tenant.setActivo(true);

        Tenant saved = tenantRepository.save(tenant);

        return toResponse(saved);
    }

    // ─── Configuración Corporativa y Personalización ────────────────────────
    /**
     * Obtiene la configuración corporativa y de personalización del tenant indicado.
     *
     * @param tenantId UUID del tenant
     * @return {@link TenantConfigResponse} con la configuración del tenant
     */
    @Transactional(readOnly = true)
    public TenantConfigResponse obtenerConfiguracion(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));
        return TenantConfigResponse.fromEntity(tenant);
    }

    /**
     * Actualiza la configuración corporativa (logo, colores, moneda, zona horaria, idioma, nombre comercial)
     * y registra el evento en la bitácora de auditoría.
     *
     * @param tenantId  UUID del tenant a actualizar
     * @param request   datos de configuración actualizados
     * @param usuarioId UUID del usuario que ejecuta la acción
     * @return {@link TenantConfigResponse} actualizado
     */
    @Transactional
    public TenantConfigResponse actualizarConfiguracion(UUID tenantId, TenantConfigUpdateRequest request, UUID usuarioId) {
        return actualizarConfiguracion(tenantId, request, usuarioId, null);
    }

    /**
     * Actualiza la configuración corporativa (logo, colores, moneda, zona horaria, idioma, nombre comercial)
     * registrando el evento en la bitácora de auditoría con la IP real del cliente.
     *
     * @param tenantId  UUID del tenant a actualizar
     * @param request   datos de configuración actualizados
     * @param usuarioId UUID del usuario que ejecuta la acción
     * @param ipOrigen  dirección IP del cliente
     * @return {@link TenantConfigResponse} actualizado
     */
    @Transactional
    public TenantConfigResponse actualizarConfiguracion(UUID tenantId, TenantConfigUpdateRequest request, UUID usuarioId, String ipOrigen) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        tenant.setNombreComercial(request.nombreComercial());
        tenant.setLogoUrl(request.logoUrl());
        if (request.colorPrimario() != null) {
            tenant.setColorPrimario(request.colorPrimario());
        }
        if (request.colorSecundario() != null) {
            tenant.setColorSecundario(request.colorSecundario());
        }
        tenant.setMoneda(request.moneda());
        tenant.setZonaHoraria(request.zonaHoraria());
        tenant.setIdioma(request.idioma());

        Tenant guardado = tenantRepository.save(tenant);

        auditoriaService.registrarEvento(
                tenantId,
                usuarioId,
                "ACTUALIZAR_CONFIGURACION",
                "TENANT",
                "Actualización de configuración corporativa del tenant: " + guardado.getNombreComercial(),
                ipOrigen
        );

        return TenantConfigResponse.fromEntity(guardado);
    }

    // ─── Mapeo interno ───────────────────────────────────────────────────────

    private TenantResponse toResponse(Tenant tenant) {
        return new TenantResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                tenant.getEstadoSuscripcion(),
                tenant.getPlanSaaS().getNombre(),
                tenant.getActivo()
        );
    }
}
