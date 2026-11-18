package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.cliente.*;
import com.saas.crm.dto.soporte.TicketSoporteResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import com.saas.crm.security.JwtService;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClientePortalService {

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final EnvioRepository envioRepository;
    private final PedidoHistorialEstadoRepository pedidoHistorialEstadoRepository;
    private final TiendaPublicaService tiendaPublicaService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final com.saas.crm.service.email.EmailVerificationService emailVerificationService;
    private final TicketSoporteRepository ticketSoporteRepository;
    private final SoporteService soporteService;

    // Validación de fortaleza mínima de contraseña: al menos 6 caracteres, al menos 1 letra y 1 número
    private static final Pattern PATTERN_LETRAS = Pattern.compile(".*[a-zA-Z].*");
    private static final Pattern PATTERN_NUMEROS = Pattern.compile(".*[0-9].*");

    /**
     * Valida la fortaleza mínima requerida para la contraseña de la cuenta cliente.
     */
    public void validarFortalezaPassword(String password) {
        if (password == null || password.length() < 6) {
            throw new BadRequestException("La contraseña debe tener al menos 6 caracteres.");
        }
        if (!PATTERN_LETRAS.matcher(password).matches() || !PATTERN_NUMEROS.matcher(password).matches()) {
            throw new BadRequestException("La contraseña debe contener al menos una letra y un número.");
        }
    }

    /**
     * Registro público de una nueva cuenta de cliente en una tienda resuelta por slug.
     * Enforza unicidad por tenant_id + email.
     */
    @Auditable(modulo = "CLIENTES", accion = "REGISTRO_PUBLICO", descripcion = "Registro público de cuenta cliente")
    @Transactional
    public ClienteAuthResponse registrarCliente(String slug, RegistroClienteRequest request) {
        Tenant tenant = tiendaPublicaService.resolverTenantPorSubdominio(slug);
        validarFortalezaPassword(request.password());

        String emailLimpio = request.email().trim().toLowerCase();
        Optional<Cliente> optCliente = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenant.getId(), emailLimpio);

        Cliente cliente;
        if (optCliente.isPresent()) {
            cliente = optCliente.get();
            // Si ya tiene una contraseña activa configurada, no permitir duplicar registro
            if (cliente.getPasswordHash() != null && !cliente.getPasswordHash().isBlank()) {
                throw new BadRequestException("Ya existe una cuenta registrada con este correo electrónico en esta tienda.");
            }
            // Si el cliente existía por compra como invitado o importación CSV, activar su cuenta
            cliente.setRazonSocialONombre(request.nombre().trim());
            if (request.telefono() != null && !request.telefono().isBlank()) {
                cliente.setTelefono(request.telefono().trim());
            }
            cliente.setPasswordHash(passwordEncoder.encode(request.password()));
            cliente.setActivo(true);
            cliente.setEmailVerificado(false);
            cliente.setIntentosFallidos(0);
            cliente.setBloqueadoHasta(null);
            cliente = clienteRepository.save(cliente);
            log.info("Cuenta de cliente activada (pendiente verificación) para cliente existente {} en tienda {}", emailLimpio, slug);
        } else {
            // Nuevo cliente desde cero
            cliente = new Cliente();
            cliente.setTenant(tenant);
            cliente.setRazonSocialONombre(request.nombre().trim());
            cliente.setEmail(emailLimpio);
            cliente.setTelefono(request.telefono() != null && !request.telefono().isBlank() ? request.telefono().trim() : null);
            cliente.setPasswordHash(passwordEncoder.encode(request.password()));
            cliente.setClvAcumulado(BigDecimal.ZERO);
            cliente.setActivo(true);
            cliente.setEmailVerificado(false);
            cliente.setIntentosFallidos(0);
            cliente.setBloqueadoHasta(null);
            cliente = clienteRepository.save(cliente);
            log.info("Nuevo cliente registrado exitosamente (pendiente verificación) {} en tienda {}", emailLimpio, slug);
        }

        // Generar token de verificación y enviar correo a Mailtrap
        emailVerificationService.generarTokenYEnviarCorreoCliente(
                cliente,
                tenant.getNombreComercial(),
                tenant.getSubdominio()
        );

        return new ClienteAuthResponse(
                null,
                cliente.getId(),
                cliente.getRazonSocialONombre(),
                cliente.getEmail(),
                cliente.getTelefono(),
                cliente.getDireccion(),
                tenant.getId(),
                tenant.getSubdominio(),
                false,
                "Registro exitoso. Se ha enviado un correo con el botón de verificación a tu bandeja de Mailtrap."
        );
    }

    /**
     * Reenvía el correo de verificación para un cliente registrado en la tienda.
     */
    @Transactional
    public com.saas.crm.dto.email.VerificacionEmailResponse reenviarVerificacionCliente(String slug, String email) {
        return emailVerificationService.reenviarVerificacionCliente(slug, email);
    }

    /**
     * Inicio de sesión de cliente en la tienda pública con limitación de intentos fallidos.
     */
    @Transactional
    public ClienteAuthResponse loginCliente(String slug, LoginClienteRequest request) {
        Tenant tenant = tiendaPublicaService.resolverTenantPorSubdominio(slug);
        String emailLimpio = request.email().trim().toLowerCase();

        Cliente cliente = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenant.getId(), emailLimpio)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas"));

        if (cliente.getPasswordHash() == null || cliente.getPasswordHash().isBlank() || !Boolean.TRUE.equals(cliente.getActivo())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }

        // Validar si la cuenta se encuentra bloqueada temporalmente
        if (cliente.getBloqueadoHasta() != null) {
            if (cliente.getBloqueadoHasta().isAfter(LocalDateTime.now())) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Cuenta bloqueada temporalmente por demasiados intentos fallidos. Por favor intente más tarde."
                );
            } else {
                // El bloqueo ya expiró
                cliente.setBloqueadoHasta(null);
                cliente.setIntentosFallidos(0);
            }
        }

        if (!passwordEncoder.matches(request.password(), cliente.getPasswordHash())) {
            int intentos = (cliente.getIntentosFallidos() != null ? cliente.getIntentosFallidos() : 0) + 1;
            cliente.setIntentosFallidos(intentos);
            if (intentos >= 5) {
                cliente.setBloqueadoHasta(LocalDateTime.now().plusMinutes(15));
                clienteRepository.save(cliente);
                log.warn("Cliente {} bloqueado por 15 minutos en tenant {} tras {} intentos", emailLimpio, tenant.getId(), intentos);
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Demasiados intentos fallidos. Cuenta bloqueada temporalmente por 15 minutos."
                );
            }
            clienteRepository.save(cliente);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
        }

        // Exigir que el correo esté verificado para permitir el acceso a su cuenta
        if (Boolean.FALSE.equals(cliente.getEmailVerificado())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tu cuenta requiere verificación de correo electrónico. Revisa tu buzón de Mailtrap para activarla."
            );
        }

        // Éxito: restablecer intentos
        cliente.setIntentosFallidos(0);
        cliente.setBloqueadoHasta(null);
        clienteRepository.save(cliente);

        String token = jwtService.generateClienteToken(cliente, tenant.getId(), tenant.getSubdominio());
        return new ClienteAuthResponse(
                token,
                cliente.getId(),
                cliente.getRazonSocialONombre(),
                cliente.getEmail(),
                cliente.getTelefono(),
                cliente.getDireccion(),
                tenant.getId(),
                tenant.getSubdominio()
        );
    }

    /**
     * Consulta el perfil de la cuenta del cliente autenticado.
     */
    @Transactional(readOnly = true)
    public ClientePerfilResponse obtenerPerfil(UUID tenantId, UUID clienteId) {
        Cliente cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        return new ClientePerfilResponse(
                cliente.getId(),
                cliente.getRazonSocialONombre(),
                cliente.getEmail(),
                cliente.getTelefono(),
                cliente.getDireccion(),
                cliente.getCiNit()
        );
    }

    /**
     * Actualiza los datos de contacto y dirección del cliente autenticado.
     */
    @Transactional
    public ClientePerfilResponse actualizarPerfil(UUID tenantId, UUID clienteId, ClienteActualizarPerfilRequest request) {
        Cliente cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        cliente.setRazonSocialONombre(request.nombre().trim());
        cliente.setTelefono(request.telefono() != null && !request.telefono().isBlank() ? request.telefono().trim() : null);
        cliente.setDireccion(request.direccion() != null && !request.direccion().isBlank() ? request.direccion().trim() : null);
        cliente.setCiNit(request.ciNit() != null && !request.ciNit().isBlank() ? request.ciNit().trim() : null);

        cliente = clienteRepository.save(cliente);
        return new ClientePerfilResponse(
                cliente.getId(),
                cliente.getRazonSocialONombre(),
                cliente.getEmail(),
                cliente.getTelefono(),
                cliente.getDireccion(),
                cliente.getCiNit()
        );
    }

    /**
     * Mapea los estados internos de pedido y envío a los estados estándar visibles al cliente:
     * PENDIENTE, PAGADO, EN_PREPARACION, ENTREGADO, CANCELADO.
     */
    public String resolverEstadoCliente(String estadoPedido, String estadoEnvio) {
        if (estadoPedido == null) return "PENDIENTE";

        String p = estadoPedido.trim().toUpperCase();
        String e = estadoEnvio != null ? estadoEnvio.trim().toUpperCase() : "";

        if (p.contains("CANCEL")) {
            return "CANCELADO";
        }
        if ("ENTREGADO".equals(e)) {
            return "ENTREGADO";
        }
        if ("EN_CAMINO".equals(e) || "PREPARACION".equals(e) || "EN_PREPARACION".equals(e)) {
            return "EN_PREPARACION";
        }
        if ("COMPLETADO".equals(p) || "PAGADO".equals(p) || "PAGADO_CONFIRMADO".equals(p)) {
            return "PAGADO";
        }
        if ("PENDIENTE".equals(p) || "PENDIENTE_PAGO".equals(p)) {
            return "PENDIENTE";
        }
        return p;
    }

    /**
     * Lista los pedidos del cliente autenticado con paginación y filtro opcional por estado.
     * Garantiza el aislamiento por tenant_id y cliente_id/email.
     */
    @Transactional(readOnly = true)
    public PageResponse<ClientePedidoResumenResponse> listarPedidosCliente(
            UUID tenantId,
            UUID clienteId,
            String filtroEstado,
            Pageable pageable) {

        Cliente cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        String email = cliente.getEmail() != null ? cliente.getEmail().trim().toLowerCase() : "";

        List<Pedido> todosPedidos = pedidoRepository.findByTenantIdAndClienteIdOrEmail(tenantId, clienteId, email);

        // Cargar mapa de envíos para resolver estado compuesto de forma defensiva sin fallos por nulos
        Map<UUID, String> estadosEnvio = new HashMap<>();
        Map<UUID, String> modalidades = new HashMap<>();
        for (Envio env : envioRepository.findByTenantId(tenantId)) {
            if (env.getPedido() != null && env.getPedido().getId() != null) {
                estadosEnvio.put(env.getPedido().getId(), env.getEstadoEnvio() != null ? env.getEstadoEnvio() : "PENDIENTE");
                modalidades.put(env.getPedido().getId(), env.getModalidad() != null ? env.getModalidad() : "RETIRO_SUCURSAL");
            }
        }

        List<ClientePedidoResumenResponse> items = new ArrayList<>();
        for (Pedido p : todosPedidos) {
            String estEnvio = estadosEnvio.get(p.getId());
            String estadoVisible = resolverEstadoCliente(p.getEstado(), estEnvio);

            if (filtroEstado != null && !filtroEstado.isBlank()) {
                String filtro = filtroEstado.trim().toUpperCase();
                if (!estadoVisible.equals(filtro)) {
                    continue;
                }
            }

            int cantItems = p.getDetalles() != null ? p.getDetalles().stream().mapToInt(PedidoDetalle::getCantidad).sum() : 0;
            String modalidad = modalidades.getOrDefault(p.getId(), "RETIRO_SUCURSAL");

            items.add(new ClientePedidoResumenResponse(
                    p.getId(),
                    p.getNumeroPedido(),
                    p.getCreatedAt(),
                    p.getTotal(),
                    estadoVisible,
                    p.getMetodoPago() != null ? p.getMetodoPago() : "QR",
                    modalidad,
                    cantItems
            ));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), items.size());
        List<ClientePedidoResumenResponse> pageContent = (start <= items.size()) ? items.subList(start, end) : Collections.emptyList();

        Page<ClientePedidoResumenResponse> page = new PageImpl<>(pageContent, pageable, items.size());

        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    /**
     * Obtiene el detalle completo de un pedido con su línea de tiempo.
     * Seguridad estricta: un cliente solo puede ver SUS pedidos.
     */
    @Transactional
    public ClientePedidoDetalleResponse obtenerDetallePedido(UUID tenantId, UUID clienteId, UUID pedidoId) {
        Cliente cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        String email = cliente.getEmail() != null ? cliente.getEmail().trim().toLowerCase() : "";

        Pedido pedido = pedidoRepository.findByIdAndTenantIdAndClienteIdOrEmailWithRelations(pedidoId, tenantId, clienteId, email)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el pedido solicitado para su cuenta."));

        if (pedido.getCliente() == null || !clienteId.equals(pedido.getCliente().getId())) {
            pedido.setCliente(cliente);
            pedidoRepository.save(pedido);
        }

        Envio envio = envioRepository.findByTenantIdAndPedidoId(tenantId, pedido.getId()).orElse(null);

        String estadoVisible = resolverEstadoCliente(pedido.getEstado(), envio != null ? envio.getEstadoEnvio() : null);

        List<ClientePedidoItemResponse> productos = pedido.getDetalles().stream().map(d -> new ClientePedidoItemResponse(
                d.getProducto() != null ? d.getProducto().getId() : null,
                d.getProducto() != null ? d.getProducto().getNombre() : "Producto",
                d.getVariante() != null ? d.getVariante().getId() : null,
                d.getVariante() != null ? d.getVariante().getNombreVariante() : null,
                d.getVariante() != null ? d.getVariante().getSku() : null,
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getSubtotal()
        )).toList();

        String sucursalNombre = pedido.getSucursal() != null
                ? pedido.getSucursal().getNombre()
                : (pedido.getSucursalOrigen() != null ? pedido.getSucursalOrigen().getNombre() : "Sucursal Principal");

        // Construir línea de tiempo estructurada
        List<ClientePedidoTimelineEventResponse> timeline = construirLineaDeTiempo(tenantId, pedido, envio, estadoVisible);

        return new ClientePedidoDetalleResponse(
                pedido.getId(),
                pedido.getNumeroPedido(),
                pedido.getCreatedAt(),
                pedido.getTotal(),
                estadoVisible,
                pedido.getMetodoPago() != null ? pedido.getMetodoPago() : "QR",
                envio != null && envio.getModalidad() != null ? envio.getModalidad() : "RETIRO_SUCURSAL",
                envio != null ? envio.getDireccionDestino() : null,
                sucursalNombre,
                envio != null ? envio.getGuiaTracking() : null,
                envio != null ? envio.getTransportista() : null,
                productos,
                timeline
        );
    }

    /**
     * Construye la línea de tiempo cronológica con estados reales o mapeados
     * (Pendiente -> Pagado -> En preparación -> Entregado).
     */
    private List<ClientePedidoTimelineEventResponse> construirLineaDeTiempo(
            UUID tenantId,
            Pedido pedido,
            Envio envio,
            String estadoActual) {

        List<PedidoHistorialEstado> historialDb = pedidoHistorialEstadoRepository
                .findByTenantIdAndPedidoIdOrderByFechaAsc(tenantId, pedido.getId());

        Map<String, PedidoHistorialEstado> mapaHistorial = new HashMap<>();
        for (PedidoHistorialEstado h : historialDb) {
            if (h.getEstado() != null) {
                mapaHistorial.put(h.getEstado().toUpperCase(), h);
            }
        }

        if ("CANCELADO".equals(estadoActual)) {
            LocalDateTime fechaCancel = mapaHistorial.containsKey("CANCELADO")
                    ? mapaHistorial.get("CANCELADO").getFecha()
                    : pedido.getCreatedAt();
            return List.of(
                    new ClientePedidoTimelineEventResponse("PENDIENTE", "Pedido Creado", "Orden registrada en el sistema", pedido.getCreatedAt(), true, false),
                    new ClientePedidoTimelineEventResponse("CANCELADO", "Pedido Cancelado", "La orden fue cancelada o expiró el tiempo de reserva", fechaCancel, true, true)
            );
        }

        // Definición de las 4 etapas estándar
        List<String> etapas = List.of("PENDIENTE", "PAGADO", "EN_PREPARACION", "ENTREGADO");
        int indiceActual = switch (estadoActual) {
            case "PENDIENTE" -> 0;
            case "PAGADO" -> 1;
            case "EN_PREPARACION" -> 2;
            case "ENTREGADO" -> 3;
            default -> 0;
        };

        List<ClientePedidoTimelineEventResponse> eventos = new ArrayList<>();

        for (int i = 0; i < etapas.size(); i++) {
            String etapa = etapas.get(i);
            boolean completado = i <= indiceActual;
            boolean actual = (i == indiceActual);

            LocalDateTime fecha = null;
            if (mapaHistorial.containsKey(etapa)) {
                fecha = mapaHistorial.get(etapa).getFecha();
            } else if (i == 0) {
                fecha = pedido.getCreatedAt();
            } else if (i <= indiceActual) {
                // Fechas estimadas de envíos/pagos si no había registro expreso en historial
                if ("ENTREGADO".equals(etapa) && envio != null && envio.getFechaEntregaReal() != null) {
                    fecha = envio.getFechaEntregaReal();
                } else if ("EN_PREPARACION".equals(etapa) && envio != null && envio.getFechaDespacho() != null) {
                    fecha = envio.getFechaDespacho();
                } else {
                    fecha = pedido.getCreatedAt().plusMinutes(i * 15L);
                }
            }

            String titulo = switch (etapa) {
                case "PENDIENTE" -> "Pedido Realizado";
                case "PAGADO" -> "Pago Confirmado";
                case "EN_PREPARACION" -> "En Preparación";
                case "ENTREGADO" -> "Pedido Entregado";
                default -> etapa;
            };

            String desc = switch (etapa) {
                case "PENDIENTE" -> "Tu pedido fue registrado en el comercio.";
                case "PAGADO" -> "El pago ha sido acreditado exitosamente.";
                case "EN_PREPARACION" -> "Estamos alistando tus productos para entrega o retiro.";
                case "ENTREGADO" -> "El pedido fue entregado con éxito. ¡Gracias por tu compra!";
                default -> "";
            };

            if (mapaHistorial.containsKey(etapa) && mapaHistorial.get(etapa).getDescripcion() != null) {
                desc = mapaHistorial.get(etapa).getDescripcion();
            }

            eventos.add(new ClientePedidoTimelineEventResponse(
                    etapa,
                    titulo,
                    desc,
                    fecha,
                    completado,
                    actual
            ));
        }

        return eventos;
    }

    /**
     * Registra un cambio de estado en la tabla de trazabilidad histórica.
     */
    @Transactional
    public void registrarEventoHistorial(Tenant tenant, Pedido pedido, String estado, String descripcion) {
        PedidoHistorialEstado evento = new PedidoHistorialEstado(tenant, pedido, estado, descripcion);
        pedidoHistorialEstadoRepository.save(evento);
    }

    /**
     * Lista los tickets de soporte registrados por el cliente autenticado.
     */
    @Transactional(readOnly = true)
    public List<TicketSoporteResponse> listarTicketsCliente(UUID tenantId, UUID clienteId) {
        return ticketSoporteRepository.findByTenantIdAndClienteIdOrderByCreatedAtDesc(tenantId, clienteId)
                .stream()
                .map(soporteService::mapearADTO)
                .collect(Collectors.toList());
    }

    /**
     * Crea un nuevo ticket de soporte desde el portal del cliente autenticado.
     */
    @Auditable(modulo = "SOPORTE", accion = "CREAR_TICKET_CLIENTE", descripcion = "Creación de ticket de soporte desde portal cliente")
    @Transactional
    public TicketSoporteResponse crearTicketCliente(UUID tenantId, UUID clienteId, TicketClienteCreateRequest request) {
        Cliente cliente = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado"));

        Pedido pedido = null;
        if (request.numeroPedido() != null && !request.numeroPedido().isBlank()) {
            pedido = pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(tenantId, request.numeroPedido().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró el pedido indicado: " + request.numeroPedido()));
            if (pedido.getCliente() != null && !pedido.getCliente().getId().equals(clienteId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El pedido no pertenece a su cuenta.");
            }
        }

        TicketSoporte ticket = new TicketSoporte();
        ticket.setTenant(cliente.getTenant());
        ticket.setCliente(cliente);
        ticket.setPedido(pedido);
        ticket.setNumeroTicket(soporteService.generarNumeroTicket(tenantId));

        String nombre = (request.nombreContacto() != null && !request.nombreContacto().isBlank())
                ? request.nombreContacto().trim()
                : cliente.getRazonSocialONombre();
        ticket.setNombreContacto(nombre);

        String email = (request.emailContacto() != null && !request.emailContacto().isBlank())
                ? request.emailContacto().trim()
                : cliente.getEmail();
        ticket.setEmailContacto(email);

        String telefono = (request.telefonoContacto() != null && !request.telefonoContacto().isBlank())
                ? request.telefonoContacto().trim()
                : cliente.getTelefono();
        ticket.setTelefonoContacto(telefono);

        ticket.setAsunto(request.asunto().trim());
        ticket.setDescripcion(request.descripcion().trim());
        ticket.setEstado("ABIERTO");
        ticket.setPrioridad("MEDIA");
        ticket.setCanalOrigen("PORTAL_CLIENTE");

        TicketSoporte guardado = ticketSoporteRepository.save(ticket);
        log.info("Ticket {} creado por cliente {} en tenant {}", guardado.getNumeroTicket(), clienteId, tenantId);
        return soporteService.mapearADTO(guardado);
    }
}

