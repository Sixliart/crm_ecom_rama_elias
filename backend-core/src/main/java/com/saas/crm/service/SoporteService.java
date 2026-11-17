package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.soporte.*;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SoporteService {

    private final TicketSoporteRepository ticketSoporteRepository;
    private final TenantRepository tenantRepository;
    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final EnvioRepository envioRepository;

    /**
     * Resuelve el tenant ID considerando usuario autenticado o parámetro opcional para SuperAdmin.
     */
    public UUID resolverTenantId(Usuario usuarioAuth, UUID tenantIdOverride) {
        if (tenantIdOverride != null) {
            return tenantIdOverride;
        }
        if (usuarioAuth != null && usuarioAuth.getTenant() != null) {
            return usuarioAuth.getTenant().getId();
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "No se pudo resolver el Tenant ID del usuario en sesión ni se especificó un tenantId válido."
        );
    }

    /**
     * Genera un correlativo único con formato TCK-YYYY-XXX por tenant.
     */
    public synchronized String generarNumeroTicket(UUID tenantId) {
        int anio = LocalDate.now().getYear();
        long correlativo = ticketSoporteRepository.countByTenantId(tenantId) + 1;
        String numeroTicket = String.format("TCK-%d-%03d", anio, correlativo);
        while (ticketSoporteRepository.existsByTenantIdAndNumeroTicket(tenantId, numeroTicket)) {
            correlativo++;
            numeroTicket = String.format("TCK-%d-%03d", anio, correlativo);
        }
        return numeroTicket;
    }

    /**
     * Registro público de un ticket desde el portal de e-commerce o consulta de rastreo.
     */
    @Auditable(modulo = "SOPORTE", accion = "CREAR_TICKET", descripcion = "Creación de ticket de soporte público")
    @Transactional
    public TicketSoporteResponse crearTicketPublico(String slug, TicketPublicoCreateRequest request) {
        log.info("Creando ticket público en tienda '{}' para pedido '{}'", slug, request.numeroPedido());

        Tenant tenant = tenantRepository.findBySubdominioIgnoreCase(slug != null ? slug.trim() : "")
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró comercio para la tienda indicada: " + slug));

        if (!Boolean.TRUE.equals(tenant.getActivo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La tienda se encuentra actualmente suspendida.");
        }

        Pedido pedido = pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(tenant.getId(), request.numeroPedido().trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No encontramos ninguna orden con el código '" + request.numeroPedido() + "' en esta tienda."));

        // Prioridad: ALTA si ya estaba entregado (reclamo post-entrega), sino MEDIA
        boolean entregado = "ENTREGADO".equalsIgnoreCase(pedido.getEstado())
                || "COMPLETADO_ENTREGADO".equalsIgnoreCase(pedido.getEstado());
        Optional<Envio> envioOpt = envioRepository.findByPedidoId(pedido.getId());
        if (envioOpt.isPresent() && "ENTREGADO".equalsIgnoreCase(envioOpt.get().getEstadoEnvio())) {
            entregado = true;
        }
        String prioridad = entregado ? "ALTA" : "MEDIA";

        TicketSoporte ticket = new TicketSoporte();
        ticket.setTenant(tenant);
        ticket.setNumeroTicket(generarNumeroTicket(tenant.getId()));
        ticket.setPedido(pedido);
        if (pedido.getCliente() != null) {
            ticket.setCliente(pedido.getCliente());
        }
        ticket.setNombreContacto(request.nombreContacto().trim());
        ticket.setEmailContacto(request.emailContacto() != null && !request.emailContacto().isBlank()
                ? request.emailContacto().trim()
                : pedido.getEmailComprador());
        ticket.setTelefonoContacto(request.telefonoContacto() != null && !request.telefonoContacto().isBlank()
                ? request.telefonoContacto().trim()
                : pedido.getTelefonoComprador());
        ticket.setAsunto(request.asunto().trim());
        ticket.setDescripcion(request.descripcion().trim());
        ticket.setPrioridad(prioridad);
        ticket.setEstado("ABIERTO");
        ticket.setCanalOrigen("TIENDA_PUBLICA");

        TicketSoporte guardado = ticketSoporteRepository.save(ticket);
        log.info("Ticket público creado con código {} para pedido {}", guardado.getNumeroTicket(), pedido.getNumeroPedido());
        return mapearADTO(guardado);
    }

    /**
     * Registro administrativo de un ticket de soporte (desde backoffice o detalle de pedido).
     */
    @Auditable(modulo = "SOPORTE", accion = "CREAR_TICKET", descripcion = "Creación de ticket de soporte administrativo")
    @Transactional
    public TicketSoporteResponse crearTicketAdmin(UUID tenantId, Usuario usuarioAuth, TicketAdminCreateRequest request) {
        log.info("Creando ticket administrativo para tenant {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado con ID: " + tenantId));

        Pedido pedido = null;
        if (request.pedidoId() != null) {
            pedido = pedidoRepository.findByIdAndTenantId(request.pedidoId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado con ID: " + request.pedidoId()));
        }

        Cliente cliente = null;
        if (request.clienteId() != null) {
            cliente = clienteRepository.findByIdAndTenantId(request.clienteId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con ID: " + request.clienteId()));
        } else if (pedido != null && pedido.getCliente() != null) {
            cliente = pedido.getCliente();
        }

        String canal = request.canalOrigen() != null && !request.canalOrigen().isBlank()
                ? request.canalOrigen().trim().toUpperCase()
                : (pedido != null ? "ADMIN_PEDIDO" : "DIRECTO");

        String prioridad = request.prioridad() != null && !request.prioridad().isBlank()
                ? request.prioridad().trim().toUpperCase()
                : "MEDIA";

        TicketSoporte ticket = new TicketSoporte();
        ticket.setTenant(tenant);
        ticket.setNumeroTicket(generarNumeroTicket(tenantId));
        ticket.setPedido(pedido);
        ticket.setCliente(cliente);
        ticket.setNombreContacto(request.nombreContacto().trim());
        ticket.setEmailContacto(request.emailContacto() != null ? request.emailContacto().trim() : null);
        ticket.setTelefonoContacto(request.telefonoContacto() != null ? request.telefonoContacto().trim() : null);
        ticket.setAsunto(request.asunto().trim());
        ticket.setDescripcion(request.descripcion().trim());
        ticket.setPrioridad(prioridad);
        ticket.setEstado("ABIERTO");
        ticket.setCanalOrigen(canal);
        // Si el usuario en sesión es del tenant, podemos preasignarlo u omitirlo según conveniencia
        if (usuarioAuth != null && usuarioAuth.getTenant() != null && tenantId.equals(usuarioAuth.getTenant().getId())) {
            ticket.setUsuarioAsignado(usuarioAuth);
        }

        TicketSoporte guardado = ticketSoporteRepository.save(ticket);
        log.info("Ticket administrativo creado con código {}", guardado.getNumeroTicket());
        return mapearADTO(guardado);
    }

    /**
     * Actualiza estado, prioridad, agente asignado y resolución de un ticket existente.
     */
    @Auditable(modulo = "SOPORTE", accion = "ACTUALIZAR_TICKET", descripcion = "Gestión y actualización de ticket de soporte")
    @Transactional
    public TicketSoporteResponse actualizarTicket(UUID tenantId, UUID ticketId, TicketUpdateRequest request) {
        log.info("Actualizando ticket {} para tenant {}", ticketId, tenantId);

        TicketSoporte ticket = ticketSoporteRepository.findByIdAndTenantId(ticketId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket no encontrado con ID: " + ticketId));

        if (request.usuarioAsignadoId() != null) {
            Usuario asignado = usuarioRepository.findById(request.usuarioAsignadoId())
                    .filter(u -> u.getTenant() != null && tenantId.equals(u.getTenant().getId()))
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "El usuario asignado no pertenece a la empresa de este ticket."));
            ticket.setUsuarioAsignado(asignado);
        } else {
            // Si viene explícitamente null en una asignación vacía
            ticket.setUsuarioAsignado(null);
        }

        String nuevoEstado = request.estado().trim().toUpperCase();
        ticket.setEstado(nuevoEstado);
        ticket.setPrioridad(request.prioridad().trim().toUpperCase());

        if (request.respuestaResolucion() != null) {
            ticket.setRespuestaResolucion(request.respuestaResolucion().trim());
        }

        if ("RESUELTO".equals(nuevoEstado) || "CERRADO".equals(nuevoEstado)) {
            if (ticket.getFechaCierre() == null) {
                ticket.setFechaCierre(LocalDateTime.now());
            }
        } else {
            ticket.setFechaCierre(null);
        }

        TicketSoporte actualizado = ticketSoporteRepository.save(ticket);
        return mapearADTO(actualizado);
    }

    /**
     * Lista tickets paginados con filtros limpios en Specification.
     */
    @Transactional(readOnly = true)
    public Page<TicketSoporteResponse> listarTickets(
            UUID tenantId,
            String estado,
            String prioridad,
            String busqueda,
            Pageable pageable) {

        Specification<TicketSoporte> spec = (root, query, cb) -> cb.equal(root.get("tenant").get("id"), tenantId);

        if (estado != null && !estado.isBlank() && !"TODOS".equalsIgnoreCase(estado.trim())) {
            String est = estado.trim().toUpperCase();
            spec = spec.and((root, query, cb) -> cb.equal(cb.upper(root.get("estado")), est));
        }

        if (prioridad != null && !prioridad.isBlank() && !"TODAS".equalsIgnoreCase(prioridad.trim())) {
            String pri = prioridad.trim().toUpperCase();
            spec = spec.and((root, query, cb) -> cb.equal(cb.upper(root.get("prioridad")), pri));
        }

        if (busqueda != null && !busqueda.isBlank()) {
            String pattern = "%" + busqueda.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("numeroTicket")), pattern),
                    cb.like(cb.lower(root.get("asunto")), pattern),
                    cb.like(cb.lower(root.get("nombreContacto")), pattern)
            ));
        }

        return ticketSoporteRepository.findAll(spec, pageable).map(this::mapearADTO);
    }

    /**
     * Obtiene un ticket por su identificador único dentro del tenant.
     */
    @Transactional(readOnly = true)
    public TicketSoporteResponse obtenerTicketPorId(UUID tenantId, UUID ticketId) {
        return ticketSoporteRepository.findByIdAndTenantId(ticketId, tenantId)
                .map(this::mapearADTO)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket no encontrado con ID: " + ticketId));
    }

    /**
     * Obtiene el resumen de métricas numéricas para el encabezado del módulo de soporte.
     */
    @Transactional(readOnly = true)
    public TicketMetricasResponse obtenerMetricas(UUID tenantId) {
        long total = ticketSoporteRepository.countByTenantId(tenantId);
        long abiertos = ticketSoporteRepository.countByTenantIdAndEstado(tenantId, "ABIERTO");
        long enProceso = ticketSoporteRepository.countByTenantIdAndEstado(tenantId, "EN_PROCESO");
        long resueltos = ticketSoporteRepository.countByTenantIdAndEstado(tenantId, "RESUELTO");
        return new TicketMetricasResponse(total, abiertos, enProceso, resueltos);
    }

    private TicketSoporteResponse mapearADTO(TicketSoporte t) {
        UUID pedidoId = t.getPedido() != null ? t.getPedido().getId() : null;
        String numeroPedido = t.getPedido() != null ? t.getPedido().getNumeroPedido() : null;
        UUID clienteId = t.getCliente() != null ? t.getCliente().getId() : null;
        String clienteNombre = t.getCliente() != null ? t.getCliente().getRazonSocialONombre() : null;
        UUID usuarioAsignadoId = t.getUsuarioAsignado() != null ? t.getUsuarioAsignado().getId() : null;
        String usuarioAsignadoNombre = t.getUsuarioAsignado() != null ? t.getUsuarioAsignado().getNombreCompleto() : null;

        return new TicketSoporteResponse(
                t.getId(),
                t.getNumeroTicket(),
                pedidoId,
                numeroPedido,
                clienteId,
                clienteNombre,
                t.getNombreContacto(),
                t.getEmailContacto(),
                t.getTelefonoContacto(),
                t.getAsunto(),
                t.getDescripcion(),
                t.getRespuestaResolucion(),
                t.getPrioridad(),
                t.getEstado(),
                t.getCanalOrigen(),
                usuarioAsignadoId,
                usuarioAsignadoNombre,
                t.getCreatedAt(),
                t.getFechaCierre()
        );
    }
}

