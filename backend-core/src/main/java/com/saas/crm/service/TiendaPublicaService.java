package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.ecommerce.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TiendaPublicaService {

    private final TenantRepository tenantRepository;
    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final PedidoRepository pedidoRepository;
    private final EnvioRepository envioRepository;

    /**
     * Resuelve el tenant correspondiente a un subdominio o slug público.
     */
    @Transactional(readOnly = true)
    public Tenant resolverTenantPorSubdominio(String subdominio) {
        if (subdominio == null || subdominio.isBlank()) {
            return tenantRepository.findBySubdominioIgnoreCase("acmecorp")
                    .orElseGet(() -> tenantRepository.findAll().stream()
                            .filter(t -> Boolean.TRUE.equals(t.getActivo()))
                            .findFirst()
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "No existe ninguna tienda activa registrada.")));
        }

        return tenantRepository.findBySubdominioIgnoreCase(subdominio.trim())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tienda con subdominio '" + subdominio + "' no encontrada."));
    }

    /**
     * Retorna la información de marca y configuración visual pública de la tienda
     * por slug.
     */
    @Transactional(readOnly = true)
    public TenantPublicInfoResponse obtenerInfoTenant(String slug) {
        Tenant tenant = resolverTenantPorSubdominio(slug);
        return new TenantPublicInfoResponse(
                tenant.getId(),
                tenant.getNombreComercial(),
                tenant.getSubdominio(),
                tenant.getLogoUrl(),
                tenant.getColorPrimario() != null ? tenant.getColorPrimario() : "#2563eb",
                tenant.getColorSecundario() != null ? tenant.getColorSecundario() : "#0f172a",
                tenant.getMoneda() != null ? tenant.getMoneda() : "BOB");
    }

    /**
     * Retorna las sucursales físicas activas asociadas al tenant resuelto por slug.
     */
    @Transactional(readOnly = true)
    public List<SucursalInfoResponse> obtenerSucursales(String slug) {
        Tenant tenant = resolverTenantPorSubdominio(slug);
        return sucursalRepository.findByTenantIdOrderByNombreAsc(tenant.getId())
                .stream()
                .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                .map(s -> new SucursalInfoResponse(s.getId(), s.getNombre(), s.getDireccion(), s.getTelefono()))
                .toList();
    }

    /**
     * Retorna únicamente los productos activos, variantes y stock disponible del
     * tenant resuelto por slug.
     */
    @Transactional(readOnly = true)
    public List<CatalogoProductoResponse> obtenerCatalogoProductos(String slug, Integer sucursalId) {
        Tenant tenant = resolverTenantPorSubdominio(slug);
        return mapearCatalogoProductos(tenant, sucursalId);
    }

    /**
     * Obtiene la información comercial pública de la tienda, sus sucursales activas
     * y el catálogo completo de productos con stock en tiempo real según la
     * sucursal seleccionada.
     */
    @Transactional(readOnly = true)
    public TiendaPublicaInfoResponse obtenerCatalogoPublico(String subdominio, Integer sucursalId) {
        Tenant tenant = resolverTenantPorSubdominio(subdominio);

        // Sucursales activas
        List<SucursalInfoResponse> sucursalesDto = obtenerSucursales(tenant.getSubdominio());

        // Catálogo de productos
        List<CatalogoProductoResponse> productosDto = mapearCatalogoProductos(tenant, sucursalId);

        return new TiendaPublicaInfoResponse(
                tenant.getId(),
                tenant.getSubdominio(),
                tenant.getNombreComercial(),
                tenant.getLogoUrl(),
                tenant.getMoneda() != null ? tenant.getMoneda() : "BOB",
                tenant.getColorPrimario() != null ? tenant.getColorPrimario() : "#2563eb",
                sucursalesDto,
                productosDto);
    }

    private List<CatalogoProductoResponse> mapearCatalogoProductos(Tenant tenant, Integer sucursalId) {
        Integer effectiveSucursalId = sucursalId;
        if (effectiveSucursalId != null) {
            Sucursal sucursal = sucursalRepository.findByIdAndTenantId(effectiveSucursalId, tenant.getId())
                    .orElseThrow(() -> new BadRequestException("La sucursal seleccionada no existe o no pertenece a este comercio."));
            if (!Boolean.TRUE.equals(sucursal.getActivo())) {
                throw new BadRequestException("La sucursal seleccionada se encuentra inactiva.");
            }
        } else {
            List<Sucursal> sucursales = sucursalRepository.findByTenantIdOrderByNombreAsc(tenant.getId())
                    .stream()
                    .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                    .toList();
            if (!sucursales.isEmpty()) {
                effectiveSucursalId = sucursales.get(0).getId();
            }
        }

        // Productos activos y cuya categoría no esté inactiva
        List<Producto> productos = productoRepository.findByTenantIdOrderByCreatedAtDesc(tenant.getId())
                .stream()
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> p.getCategoria() == null || Boolean.TRUE.equals(p.getCategoria().getActivo()))
                .toList();

        List<CatalogoProductoResponse> productosDto = new ArrayList<>();

        for (Producto prod : productos) {
            List<CatalogoVarianteResponse> variantesDto = new ArrayList<>();
            for (VarianteProducto var : prod.getVariantes()) {
                if (Boolean.TRUE.equals(var.getActivo())) {
                    int disponible = 0;
                    if (effectiveSucursalId != null) {
                        disponible = stockSucursalRepository
                                .findBySucursalIdAndVarianteProductoId(effectiveSucursalId, var.getId())
                                .map(StockSucursal::getStockDisponible)
                                .orElse(0);
                    } else {
                        disponible = stockSucursalRepository
                                .findByVarianteProductoIdAndTenantId(var.getId(), tenant.getId())
                                .stream()
                                .mapToInt(StockSucursal::getStockDisponible)
                                .sum();
                    }

                    variantesDto.add(new CatalogoVarianteResponse(
                            var.getId(),
                            var.getSku(),
                            var.getNombreVariante(),
                            var.getPrecio(),
                            disponible,
                            disponible > 0));
                }
            }

            if (!variantesDto.isEmpty()) {
                String catNombre = prod.getCategoria() != null ? prod.getCategoria().getNombre() : "General";
                productosDto.add(new CatalogoProductoResponse(
                        prod.getId(),
                        prod.getNombre(),
                        prod.getDescripcion(),
                        catNombre,
                        prod.getImagenUrl(),
                        variantesDto));
            }
        }

        return productosDto;
    }

    /**
     * Rastreo público y trazabilidad de orden para clientes de la tienda online.
     *
     * @param slug Subdominio o slug de la tienda
     * @param numeroPedido Código o número de orden
     * @param email Correo electrónico de validación (opcional)
     * @return {@link RastreoPedidoPublicoResponse} con estado de preparación, courier y artículos
     */
    @Transactional(readOnly = true)
    public RastreoPedidoPublicoResponse rastrearPedido(String slug, String numeroPedido, String email) {
        if (numeroPedido == null || numeroPedido.isBlank()) {
            throw new ResourceNotFoundException("No encontramos ninguna orden con ese código en esta tienda.");
        }

        Tenant tenant = resolverTenantPorSubdominio(slug);

        Pedido pedido = pedidoRepository.findByTenantIdAndNumeroPedidoIgnoreCase(tenant.getId(), numeroPedido.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos ninguna orden con ese código en esta tienda."));

        if (email != null && !email.isBlank()) {
            String emailLimpio = email.trim().toLowerCase();
            String compradorEmail = pedido.getEmailComprador() != null ? pedido.getEmailComprador().trim().toLowerCase() : "";
            String clienteEmail = (pedido.getCliente() != null && pedido.getCliente().getEmail() != null)
                    ? pedido.getCliente().getEmail().trim().toLowerCase() : "";

            if (!emailLimpio.equals(compradorEmail) && !emailLimpio.equals(clienteEmail)) {
                throw new ResourceNotFoundException("No encontramos ninguna orden con ese código en esta tienda.");
            }
        }

        Envio envio = envioRepository.findByTenantIdAndPedidoId(tenant.getId(), pedido.getId()).orElse(null);

        List<RastreoItemResponse> items = pedido.getDetalles().stream().map(d -> new RastreoItemResponse(
                d.getProducto() != null ? d.getProducto().getNombre() : "Producto",
                d.getVariante() != null ? d.getVariante().getNombreVariante() : null,
                d.getCantidad(),
                d.getSubtotal()
        )).toList();

        String sucursalNombre = pedido.getSucursal() != null
                ? pedido.getSucursal().getNombre()
                : (pedido.getSucursalOrigen() != null ? pedido.getSucursalOrigen().getNombre() : null);

        String modalidad = envio != null && envio.getModalidad() != null ? envio.getModalidad() : "RETIRO_SUCURSAL";
        String estadoEnvio = envio != null && envio.getEstadoEnvio() != null ? envio.getEstadoEnvio() : "PENDIENTE";
        String guiaTracking = envio != null ? envio.getGuiaTracking() : null;
        String transportista = envio != null ? envio.getTransportista() : null;

        return new RastreoPedidoPublicoResponse(
                pedido.getNumeroPedido(),
                pedido.getEstado(),
                pedido.getCreatedAt(),
                modalidad,
                estadoEnvio,
                guiaTracking,
                transportista,
                sucursalNombre,
                items,
                pedido.getTotal(),
                tenant.getMoneda() != null ? tenant.getMoneda() : "BOB"
        );
    }
}
