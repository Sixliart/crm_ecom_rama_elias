package com.saas.crm.service;

import com.saas.crm.domain.entity.Cliente;
import com.saas.crm.domain.entity.Pedido;
import com.saas.crm.domain.entity.PedidoDetalle;
import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.admin.cliente.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.ClienteRepository;
import com.saas.crm.repository.PedidoRepository;
import com.saas.crm.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Servicio para la gestión administrativa de Clientes en /admin/clientes.
 * Permite visualizar tanto clientes registrados en el portal como compradores de la tienda online y POS.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClienteAdminService {

    private final ClienteRepository clienteRepository;
    private final PedidoRepository pedidoRepository;
    private final TenantRepository tenantRepository;

    /**
     * Resuelve el tenantId a partir del usuario en sesión o del parámetro opcional (para SuperAdmin).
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
                "No se pudo resolver el Tenant ID del usuario en sesión."
        );
    }

    /**
     * Vincula pedidos históricos o huérfanos que tengan email o nombre pero no cliente_id.
     */
    @Transactional
    public void sincronizarPedidosHuerfanos(UUID tenantId) {
        try {
            List<Pedido> huerfanos = pedidoRepository.findUnlinkedPedidosByTenantId(tenantId);
            if (huerfanos.isEmpty()) {
                return;
            }

            Tenant tenant = tenantRepository.findById(tenantId).orElse(null);
            if (tenant == null) return;

            for (Pedido p : huerfanos) {
                String email = p.getEmailComprador() != null ? p.getEmailComprador().trim() : null;
                String ciNit = p.getCiNitComprador() != null ? p.getCiNitComprador().trim() : null;
                String nombre = p.getNombreComprador() != null ? p.getNombreComprador().trim() : "Cliente Tienda";

                Cliente cli = null;
                if (email != null && !email.isBlank()) {
                    cli = clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantId, email).orElse(null);
                }
                if (cli == null && ciNit != null && !ciNit.isBlank()) {
                    cli = clienteRepository.findByTenantIdAndCiNit(tenantId, ciNit).orElse(null);
                }

                if (cli == null && ((email != null && !email.isBlank()) || (nombre != null && !nombre.isBlank()))) {
                    cli = new Cliente();
                    cli.setTenant(tenant);
                    cli.setRazonSocialONombre(nombre);
                    cli.setEmail(email);
                    cli.setTelefono(p.getTelefonoComprador());
                    cli.setCiNit(ciNit);
                    cli.setClvAcumulado(p.getTotal() != null ? p.getTotal() : BigDecimal.ZERO);
                    cli.setActivo(true);
                    cli = clienteRepository.save(cli);
                }

                if (cli != null) {
                    p.setCliente(cli);
                    pedidoRepository.save(p);
                }
            }
        } catch (Exception ex) {
            log.warn("Error no bloqueante al sincronizar pedidos huérfanos en tenant {}: {}", tenantId, ex.getMessage());
        }
    }

    /**
     * Lista todos los clientes del tenant con datos consolidados de compras y filtros opcionales.
     */
    @Transactional(readOnly = true)
    public List<ClienteAdminListResponse> listarClientes(UUID tenantId, String search, String filtro) {
        // Sincronizar pedidos huérfanos antes de listar para reflejar las últimas compras
        sincronizarPedidosHuerfanos(tenantId);

        List<Cliente> clientes = clienteRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        // Mapear y calcular métricas de pedidos para cada cliente
        List<ClienteAdminListResponse> result = new ArrayList<>();
        for (Cliente cli : clientes) {
            List<Pedido> pedidos = pedidoRepository.findByTenantIdAndClienteIdOrderByCreatedAtDesc(tenantId, cli.getId());

            long totalPedidos = pedidos.size();
            LocalDateTime fechaUltimaCompra = pedidos.isEmpty() ? null : pedidos.get(0).getCreatedAt();

            BigDecimal totalCompras = pedidos.stream()
                    .filter(p -> !"CANCELADO".equalsIgnoreCase(p.getEstado()))
                    .map(Pedido::getTotal)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal clvFinal = (cli.getClvAcumulado() != null && cli.getClvAcumulado().compareTo(BigDecimal.ZERO) > 0)
                    ? cli.getClvAcumulado()
                    : totalCompras;

            String origen = determinarOrigen(cli, totalPedidos);

            result.add(new ClienteAdminListResponse(
                    cli.getId(),
                    cli.getRazonSocialONombre(),
                    cli.getCiNit(),
                    cli.getEmail(),
                    cli.getTelefono(),
                    cli.getDireccion(),
                    clvFinal,
                    totalPedidos,
                    fechaUltimaCompra,
                    cli.getActivo(),
                    origen,
                    cli.getCreatedAt()
            ));
        }

        // Aplicar filtros en memoria
        return result.stream()
                .filter(c -> aplicarFiltroTexto(c, search))
                .filter(c -> aplicarFiltroEstado(c, filtro))
                .toList();
    }

    /**
     * Retorna el detalle completo de un cliente específico incluyendo su lista histórica de pedidos.
     */
    @Transactional(readOnly = true)
    public ClienteAdminDetailResponse obtenerClientePorId(UUID tenantId, UUID clienteId) {
        Cliente cli = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + clienteId));

        List<Pedido> pedidos = pedidoRepository.findByTenantIdAndClienteIdOrderByCreatedAtDesc(tenantId, cli.getId());

        long totalPedidos = pedidos.size();
        LocalDateTime fechaUltimaCompra = pedidos.isEmpty() ? null : pedidos.get(0).getCreatedAt();

        BigDecimal totalGastado = pedidos.stream()
                .filter(p -> !"CANCELADO".equalsIgnoreCase(p.getEstado()))
                .map(Pedido::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal clvFinal = (cli.getClvAcumulado() != null && cli.getClvAcumulado().compareTo(BigDecimal.ZERO) > 0)
                ? cli.getClvAcumulado()
                : totalGastado;

        BigDecimal ticketPromedio = totalPedidos > 0
                ? clvFinal.divide(BigDecimal.valueOf(totalPedidos), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<ClienteAdminPedidoItemResponse> pedidosResponse = pedidos.stream()
                .map(p -> {
                    int cantItems = p.getDetalles().stream().mapToInt(PedidoDetalle::getCantidad).sum();
                    String prodResumen = p.getDetalles().stream()
                            .map(d -> (d.getProducto() != null ? d.getProducto().getNombre() : "Item") + " (x" + d.getCantidad() + ")")
                            .collect(Collectors.joining(", "));

                    return new ClienteAdminPedidoItemResponse(
                            p.getId(),
                            p.getNumeroPedido(),
                            p.getTotal(),
                            p.getEstado(),
                            p.getMetodoPago(),
                            p.getCanalOrigen(),
                            p.getSucursal() != null ? p.getSucursal().getNombre() : "Sucursal Principal",
                            p.getCreatedAt(),
                            cantItems,
                            prodResumen
                    );
                })
                .toList();

        boolean tienePortalAuth = cli.getPasswordHash() != null && !cli.getPasswordHash().isBlank();
        String origen = determinarOrigen(cli, totalPedidos);

        return new ClienteAdminDetailResponse(
                cli.getId(),
                cli.getRazonSocialONombre(),
                cli.getCiNit(),
                cli.getEmail(),
                cli.getTelefono(),
                cli.getDireccion(),
                clvFinal,
                totalPedidos,
                ticketPromedio,
                fechaUltimaCompra,
                cli.getActivo(),
                origen,
                tienePortalAuth,
                cli.getCreatedAt(),
                pedidosResponse
        );
    }

    /**
     * Calcula estadísticas generales del módulo de clientes para el tenant.
     */
    @Transactional(readOnly = true)
    public ClienteAdminEstadisticasResponse obtenerEstadisticas(UUID tenantId) {
        List<Cliente> clientes = clienteRepository.findByTenantId(tenantId);
        long totalClientes = clientes.size();
        long clientesActivos = clientes.stream().filter(c -> Boolean.TRUE.equals(c.getActivo())).count();

        long clientesConCompras = 0;
        BigDecimal totalFacturado = BigDecimal.ZERO;

        for (Cliente cli : clientes) {
            long pCount = pedidoRepository.countByTenantIdAndClienteId(tenantId, cli.getId());
            if (pCount > 0) {
                clientesConCompras++;
            }
            if (cli.getClvAcumulado() != null) {
                totalFacturado = totalFacturado.add(cli.getClvAcumulado());
            }
        }

        BigDecimal ticketPromedioGeneral = clientesConCompras > 0
                ? totalFacturado.divide(BigDecimal.valueOf(clientesConCompras), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        return new ClienteAdminEstadisticasResponse(
                totalClientes,
                clientesActivos,
                clientesConCompras,
                totalFacturado,
                ticketPromedioGeneral
        );
    }

    /**
     * Registra manualmente un nuevo cliente desde el panel administrativo.
     */
    @Transactional
    public ClienteAdminListResponse crearCliente(UUID tenantId, ClienteAdminCreateRequest req) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado."));

        if (req.email() != null && !req.email().isBlank()) {
            String emailLimpio = req.email().trim().toLowerCase();
            if (clienteRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, emailLimpio)) {
                throw new BadRequestException("Ya existe un cliente con el correo electrónico: " + emailLimpio);
            }
        }

        if (req.ciNit() != null && !req.ciNit().isBlank()) {
            String ciNitLimpio = req.ciNit().trim();
            if (clienteRepository.existsByTenantIdAndCiNit(tenantId, ciNitLimpio)) {
                throw new BadRequestException("Ya existe un cliente con el CI/NIT: " + ciNitLimpio);
            }
        }

        Cliente cliente = new Cliente();
        cliente.setTenant(tenant);
        cliente.setRazonSocialONombre(req.razonSocialONombre().trim());
        cliente.setCiNit(req.ciNit() != null ? req.ciNit().trim() : null);
        cliente.setEmail(req.email() != null ? req.email().trim().toLowerCase() : null);
        cliente.setTelefono(req.telefono() != null ? req.telefono().trim() : null);
        cliente.setDireccion(req.direccion() != null ? req.direccion().trim() : null);
        cliente.setClvAcumulado(BigDecimal.ZERO);
        cliente.setActivo(true);
        cliente.setIntentosFallidos(0);

        Cliente guardado = clienteRepository.save(cliente);

        return new ClienteAdminListResponse(
                guardado.getId(),
                guardado.getRazonSocialONombre(),
                guardado.getCiNit(),
                guardado.getEmail(),
                guardado.getTelefono(),
                guardado.getDireccion(),
                guardado.getClvAcumulado(),
                0L,
                null,
                guardado.getActivo(),
                "MANUAL",
                guardado.getCreatedAt()
        );
    }

    /**
     * Actualiza la información de un cliente existente.
     */
    @Transactional
    public ClienteAdminListResponse actualizarCliente(UUID tenantId, UUID clienteId, ClienteAdminUpdateRequest req) {
        Cliente cli = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + clienteId));

        if (req.email() != null && !req.email().isBlank()) {
            String emailLimpio = req.email().trim().toLowerCase();
            clienteRepository.findByTenantIdAndEmailIgnoreCase(tenantId, emailLimpio)
                    .ifPresent(existente -> {
                        if (!existente.getId().equals(clienteId)) {
                            throw new BadRequestException("Ya existe otro cliente con el correo: " + emailLimpio);
                        }
                    });
            cli.setEmail(emailLimpio);
        } else {
            cli.setEmail(null);
        }

        if (req.ciNit() != null && !req.ciNit().isBlank()) {
            String ciNitLimpio = req.ciNit().trim();
            clienteRepository.findByTenantIdAndCiNit(tenantId, ciNitLimpio)
                    .ifPresent(existente -> {
                        if (!existente.getId().equals(clienteId)) {
                            throw new BadRequestException("Ya existe otro cliente con el CI/NIT: " + ciNitLimpio);
                        }
                    });
            cli.setCiNit(ciNitLimpio);
        } else {
            cli.setCiNit(null);
        }

        cli.setRazonSocialONombre(req.razonSocialONombre().trim());
        cli.setTelefono(req.telefono() != null ? req.telefono().trim() : null);
        cli.setDireccion(req.direccion() != null ? req.direccion().trim() : null);

        if (req.activo() != null) {
            cli.setActivo(req.activo());
        }

        Cliente guardado = clienteRepository.save(cli);

        long totalPedidos = pedidoRepository.countByTenantIdAndClienteId(tenantId, guardado.getId());
        String origen = determinarOrigen(guardado, totalPedidos);

        return new ClienteAdminListResponse(
                guardado.getId(),
                guardado.getRazonSocialONombre(),
                guardado.getCiNit(),
                guardado.getEmail(),
                guardado.getTelefono(),
                guardado.getDireccion(),
                guardado.getClvAcumulado(),
                totalPedidos,
                null,
                guardado.getActivo(),
                origen,
                guardado.getCreatedAt()
        );
    }

    /**
     * Alterna el estado activo/inactivo del cliente.
     */
    @Transactional
    public void cambiarEstado(UUID tenantId, UUID clienteId, boolean activo) {
        Cliente cli = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + clienteId));
        cli.setActivo(activo);
        clienteRepository.save(cli);
    }

    /**
     * Elimina lógicamente o físicamente un cliente. Si tiene pedidos asociados, se desactiva.
     */
    @Transactional
    public void eliminarCliente(UUID tenantId, UUID clienteId) {
        Cliente cli = clienteRepository.findByIdAndTenantId(clienteId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + clienteId));

        long pedidosCount = pedidoRepository.countByTenantIdAndClienteId(tenantId, clienteId);
        if (pedidosCount > 0) {
            // No borrar físicamente para mantener integridad contable y de ventas
            cli.setActivo(false);
            clienteRepository.save(cli);
        } else {
            clienteRepository.delete(cli);
        }
    }

    // ─── Métodos Auxiliares ──────────────────────────────────────────────

    private String determinarOrigen(Cliente cli, long totalPedidos) {
        if (cli.getPasswordHash() != null && !cli.getPasswordHash().isBlank()) {
            return "PORTAL_WEB";
        }
        if (cli.getLeadOrigen() != null) {
            return "CRM_LEAD";
        }
        if (totalPedidos > 0) {
            return "TIENDA_ONLINE";
        }
        return "REGISTRO_MANUAL";
    }

    private boolean aplicarFiltroTexto(ClienteAdminListResponse c, String search) {
        if (search == null || search.isBlank()) return true;
        String q = search.trim().toLowerCase();
        return (c.razonSocialONombre() != null && c.razonSocialONombre().toLowerCase().contains(q))
                || (c.email() != null && c.email().toLowerCase().contains(q))
                || (c.ciNit() != null && c.ciNit().toLowerCase().contains(q))
                || (c.telefono() != null && c.telefono().toLowerCase().contains(q))
                || (c.direccion() != null && c.direccion().toLowerCase().contains(q));
    }

    private boolean aplicarFiltroEstado(ClienteAdminListResponse c, String filtro) {
        if (filtro == null || filtro.isBlank() || "TODOS".equalsIgnoreCase(filtro)) return true;
        return switch (filtro.toUpperCase()) {
            case "CON_COMPRAS" -> c.totalPedidos() > 0;
            case "SIN_COMPRAS" -> c.totalPedidos() == 0;
            case "ACTIVOS" -> Boolean.TRUE.equals(c.activo());
            case "INACTIVOS" -> Boolean.FALSE.equals(c.activo());
            case "PORTAL_WEB" -> "PORTAL_WEB".equals(c.origen());
            case "TIENDA_ONLINE" -> "TIENDA_ONLINE".equals(c.origen());
            default -> true;
        };
    }
}
