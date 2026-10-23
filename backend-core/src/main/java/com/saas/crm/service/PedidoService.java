package com.saas.crm.service;

import com.saas.crm.domain.entity.Pedido;
import com.saas.crm.domain.entity.PedidoDetalle;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.pedido.PedidoDetailResponse;
import com.saas.crm.dto.pedido.PedidoDetalleItemResponse;
import com.saas.crm.dto.pedido.PedidoListResponse;
import com.saas.crm.repository.PedidoDetalleRepository;
import com.saas.crm.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión de ventas y pedidos del tenant.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository pedidoDetalleRepository;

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
                "No se pudo resolver el Tenant ID del usuario en sesión ni se especificó un tenantId válido."
        );
    }

    /**
     * Lista todos los pedidos del tenant autenticado ordenados por fecha descendente.
     */
    @Transactional(readOnly = true)
    public List<PedidoListResponse> listarPedidos(UUID tenantId) {
        List<Pedido> pedidos = pedidoRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        return pedidos.stream().map(this::toListResponse).toList();
    }

    /**
     * Obtiene el detalle completo de una orden con sus líneas de productos asociadas.
     */
    @Transactional(readOnly = true)
    public PedidoDetailResponse obtenerPedidoPorId(UUID tenantId, UUID id) {
        Pedido pedido = pedidoRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado."));

        List<PedidoDetalle> detalles = pedidoDetalleRepository.findByPedidoIdWithRelations(id);

        List<PedidoDetalleItemResponse> itemResponses = detalles.stream().map(d -> new PedidoDetalleItemResponse(
                d.getId(),
                d.getProducto() != null ? d.getProducto().getId() : null,
                d.getProducto() != null ? d.getProducto().getNombre() : "Producto Eliminado",
                d.getVariante() != null ? d.getVariante().getId() : null,
                d.getVariante() != null ? d.getVariante().getNombreVariante() : null,
                d.getVariante() != null ? d.getVariante().getSku() : null,
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getSubtotal()
        )).toList();

        return new PedidoDetailResponse(
                pedido.getId(),
                pedido.getNumeroPedido(),
                pedido.getCliente() != null ? pedido.getCliente().getId() : null,
                pedido.getCliente() != null ? pedido.getCliente().getRazonSocialONombre() : "Cliente General",
                pedido.getCliente() != null ? pedido.getCliente().getEmail() : null,
                pedido.getCliente() != null ? pedido.getCliente().getCiNit() : null,
                pedido.getCliente() != null ? pedido.getCliente().getTelefono() : null,
                pedido.getSucursal() != null ? pedido.getSucursal().getId() : null,
                pedido.getSucursal() != null ? pedido.getSucursal().getNombre() : "Casa Matriz",
                pedido.getVendedor() != null ? pedido.getVendedor().getId() : null,
                pedido.getVendedor() != null ? pedido.getVendedor().getNombreCompleto() : "Online / Sistema",
                pedido.getTotal(),
                pedido.getEstado(),
                pedido.getCreatedAt(),
                itemResponses
        );
    }

    private PedidoListResponse toListResponse(Pedido p) {
        return new PedidoListResponse(
                p.getId(),
                p.getNumeroPedido(),
                p.getCliente() != null ? p.getCliente().getId() : null,
                p.getCliente() != null ? p.getCliente().getRazonSocialONombre() : "Cliente General",
                p.getCliente() != null ? p.getCliente().getEmail() : null,
                p.getSucursal() != null ? p.getSucursal().getId() : null,
                p.getSucursal() != null ? p.getSucursal().getNombre() : "Casa Matriz",
                p.getVendedor() != null ? p.getVendedor().getId() : null,
                p.getVendedor() != null ? p.getVendedor().getNombreCompleto() : "Online / Sistema",
                p.getTotal(),
                p.getEstado(),
                p.getCreatedAt()
        );
    }
}
