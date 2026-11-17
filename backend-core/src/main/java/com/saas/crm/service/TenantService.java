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
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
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
    private final com.saas.crm.repository.TiendaTemaRepository tiendaTemaRepository;
    private final NamedParameterJdbcTemplate jdbcTemplate;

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

        // Sincronizar tema de tienda existente con los colores corporativos y logo si ya existe
        if (tiendaTemaRepository != null) {
            tiendaTemaRepository.findByTenantId(tenantId).ifPresent(tema -> {
                if (guardado.getColorPrimario() != null) {
                    tema.setColorPrimario(guardado.getColorPrimario());
                }
                if (guardado.getColorSecundario() != null) {
                    tema.setColorSecundario(guardado.getColorSecundario());
                }
                if (guardado.getLogoUrl() != null) {
                    tema.setLogoUrl(guardado.getLogoUrl());
                }
                tiendaTemaRepository.save(tema);
            });
        }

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

    /**
     * Elimina permanentemente un tenant y toda su cascada integral de datos:
     * chatbots, tickets de soporte, auditorías e importaciones, carritos, pedidos,
     * historial de estados, pagos, envíos, CRM (interacciones, oportunidades, clientes, leads),
     * inventario (movimientos, stock, variantes, productos, categorías, sucursales),
     * pagos de suscripciones, permisos de roles, usuarios del tenant, roles y el registro del tenant.
     *
     * @param tenantId UUID del tenant a eliminar
     * @param usuarioEjecutorId UUID del usuario SuperAdmin que ejecuta la acción
     * @param ipOrigen IP del cliente para la auditoría
     */
    @Transactional
    public void eliminarTenantYDatos(UUID tenantId, UUID usuarioEjecutorId, String ipOrigen) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        String nombreComercial = tenant.getNombreComercial();
        String subdominio = tenant.getSubdominio();

        MapSqlParameterSource params = new MapSqlParameterSource("tenantId", tenantId);

        // 1. Chatbot y FAQs
        jdbcTemplate.update("DELETE FROM mensaje_chatbot WHERE conversacion_id IN (SELECT id FROM conversacion_chatbot WHERE tenant_id = :tenantId)", params);
        jdbcTemplate.update("DELETE FROM conversacion_chatbot WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM faq_tenant WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM configuracion_chatbot WHERE tenant_id = :tenantId", params);

        // 2. Postventa / Soporte
        jdbcTemplate.update("DELETE FROM ticket_soporte WHERE tenant_id = :tenantId", params);

        // 3. Auditoría e importaciones del tenant
        jdbcTemplate.update("DELETE FROM bitacora_auditoria WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM importacion_auditoria WHERE tenant_id = :tenantId", params);

        // 4. Dashboard y permisos de campos
        jdbcTemplate.update("DELETE FROM dashboard_config WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM permiso_campo WHERE tenant_id = :tenantId", params);

        // 5. Tema de Tienda Pública
        jdbcTemplate.update("DELETE FROM tienda_tema WHERE tenant_id = :tenantId", params);

        // 6. E-Commerce Carrito
        jdbcTemplate.update("DELETE FROM carrito_item WHERE carrito_id IN (SELECT id FROM carrito WHERE tenant_id = :tenantId)", params);
        jdbcTemplate.update("DELETE FROM carrito WHERE tenant_id = :tenantId", params);

        // 7. Sesión pago QR (desvincular si apunta a este tenant)
        jdbcTemplate.update("UPDATE sesion_pago_qr SET tenant_creado_id = NULL WHERE tenant_creado_id = :tenantId", params);

        // 8. Pedidos, Historial, Envíos, Pagos y Detalles
        jdbcTemplate.update("DELETE FROM pedido_historial_estado WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM envio WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM pago WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM pedido_detalle WHERE pedido_id IN (SELECT id FROM pedido WHERE tenant_id = :tenantId)", params);
        jdbcTemplate.update("DELETE FROM pedido WHERE tenant_id = :tenantId", params);

        // 9. CRM: Interacciones, Oportunidades, Clientes, Leads
        jdbcTemplate.update("DELETE FROM interaccion_crm WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM oportunidad WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM cliente WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM lead WHERE tenant_id = :tenantId", params);

        // 10. Inventario: Movimientos, Stock, Variantes, Productos, Categorías (desanidar primero) y Sucursales
        jdbcTemplate.update("DELETE FROM movimiento_inventario WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM stock_sucursal WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM variante_producto WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM producto WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("UPDATE categoria SET categoria_padre_id = NULL WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM categoria WHERE tenant_id = :tenantId", params);
        jdbcTemplate.update("DELETE FROM sucursal WHERE tenant_id = :tenantId", params);

        // 11. Suscripciones SaaS
        jdbcTemplate.update("DELETE FROM pago_suscripcion_saas WHERE tenant_id = :tenantId", params);

        // 12. Permisos de roles personalizados del tenant
        jdbcTemplate.update("DELETE FROM rol_permiso WHERE rol_id IN (SELECT id FROM rol WHERE tenant_id = :tenantId)", params);

        // 13. Usuarios del tenant
        jdbcTemplate.update("DELETE FROM usuario WHERE tenant_id = :tenantId", params);

        // 14. Roles del tenant
        jdbcTemplate.update("DELETE FROM rol WHERE tenant_id = :tenantId", params);

        // 15. Eliminar el Tenant
        jdbcTemplate.update("DELETE FROM tenant WHERE id = :tenantId", params);

        // 16. Registrar evento en bitácora de auditoría global de SuperAdmin
        auditoriaService.registrarEvento(
                null,
                usuarioEjecutorId,
                "ELIMINAR_TENANT",
                "SAAS_TENANT",
                "Eliminación permanente del tenant '" + nombreComercial + "' (" + subdominio + ") y toda su información.",
                ipOrigen
        );
    }

    /**
     * Modifica el estado comercial (ACTIVO, SUSPENDIDO, TRIAL, CANCELADO) y habilita/deshabilita el tenant.
     */
    @Transactional
    public TenantResponse cambiarEstado(UUID tenantId, String nuevoEstado, Boolean activo, UUID usuarioEjecutorId, String ipOrigen) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        if (nuevoEstado != null && !nuevoEstado.isBlank()) {
            tenant.setEstadoSuscripcion(nuevoEstado.toUpperCase());
        }
        if (activo != null) {
            tenant.setActivo(activo);
        }

        Tenant guardado = tenantRepository.save(tenant);

        auditoriaService.registrarEvento(
                tenant.getId(),
                usuarioEjecutorId,
                "ACTUALIZAR_ESTADO_TENANT",
                "SAAS_TENANT",
                "Cambio de estado del tenant a " + tenant.getEstadoSuscripcion() + " (activo=" + tenant.getActivo() + ")",
                ipOrigen
        );

        return toResponse(guardado);
    }

    /**
     * Asigna un nuevo plan comercial SaaS al tenant y opcionalmente extiende la vigencia.
     */
    @Transactional
    public TenantResponse cambiarPlan(UUID tenantId, Integer planSaaSId, Integer diasVigencia, UUID usuarioEjecutorId, String ipOrigen) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        PlanSaaS plan = planSaaSRepository.findById(planSaaSId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan SaaS no encontrado con ID: " + planSaaSId));

        tenant.setPlanSaaS(plan);

        if (diasVigencia != null && diasVigencia > 0) {
            LocalDateTime base = tenant.getFechaVencimientoPlan() != null && tenant.getFechaVencimientoPlan().isAfter(LocalDateTime.now())
                    ? tenant.getFechaVencimientoPlan()
                    : LocalDateTime.now();
            tenant.setFechaVencimientoPlan(base.plusDays(diasVigencia));
        }

        Tenant guardado = tenantRepository.save(tenant);

        auditoriaService.registrarEvento(
                tenant.getId(),
                usuarioEjecutorId,
                "ACTUALIZAR_PLAN_TENANT",
                "SAAS_TENANT",
                "Cambio de plan a '" + plan.getNombre() + "'",
                ipOrigen
        );

        return toResponse(guardado);
    }

    // ─── Mapeo interno ───────────────────────────────────────────────────────

    private java.time.LocalDateTime obtenerUltimoAcceso(UUID tenantId) {
        try {
            org.springframework.jdbc.core.namedparam.MapSqlParameterSource params =
                    new org.springframework.jdbc.core.namedparam.MapSqlParameterSource("tenantId", tenantId);
            java.sql.Timestamp ts = jdbcTemplate.queryForObject(
                    "SELECT MAX(fecha_hora) FROM bitacora_auditoria WHERE tenant_id = :tenantId",
                    params,
                    java.sql.Timestamp.class
            );
            return ts != null ? ts.toLocalDateTime() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private TenantResponse toResponse(Tenant tenant) {
        java.time.LocalDateTime ultimoAcceso = obtenerUltimoAcceso(tenant.getId());
        if (ultimoAcceso == null) {
            ultimoAcceso = tenant.getCreatedAt();
        }
        return new TenantResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                tenant.getEstadoSuscripcion(),
                tenant.getPlanSaaS() != null ? tenant.getPlanSaaS().getId() : null,
                tenant.getPlanSaaS() != null ? tenant.getPlanSaaS().getNombre() : "Sin Plan",
                tenant.getActivo(),
                tenant.getCreatedAt(),
                ultimoAcceso,
                tenant.getFechaVencimientoPlan()
        );
    }
}
