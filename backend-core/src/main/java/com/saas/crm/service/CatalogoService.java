package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.inventario.*;
import com.saas.crm.dto.tema.ImagenUploadResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

/**
 * Servicio de negocio para la gestión del catálogo de productos y sus variantes.
 *
 * <h3>Reglas de negocio implementadas:</h3>
 * <ol>
 *   <li><b>Candado SaaS</b>: al crear un producto, valida que el conteo de productos
 *       activos del tenant no exceda {@code limiteProductos} de su plan.</li>
 *   <li><b>Unicidad de SKU</b>: ninguna variante puede usar un SKU ya registrado
 *       en el mismo tenant.</li>
 *   <li><b>Inicialización de Stock</b>: si una variante trae {@code stockInicial} &gt; 0
 *       y un {@code sucursalIdInicial}, se crea el registro {@link StockSucursal}
 *       correspondiente en la misma transacción.</li>
 *   <li><b>Coherencia de Stock</b>: al ajustar stock, el stock físico no puede ser
 *       menor al stock reservado existente.</li>
 *   <li><b>Baja Lógica</b>: el toggle de activo/inactivo no elimina datos ni rompe
 *       integridad referencial.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CatalogoService {

    private final ProductoRepository productoRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final CategoriaRepository categoriaRepository;
    private final SucursalRepository sucursalRepository;
    private final TenantRepository tenantRepository;
    private final KardexService kardexService;

    // ─── Listar Productos ─────────────────────────────────────────────────────

    /**
     * Devuelve todos los productos del tenant, del más reciente al más antiguo.
     *
     * @param tenantId UUID del tenant autenticado
     * @return lista de {@link ProductoResponse} con sus variantes
     */
    @Transactional(readOnly = true)
    public List<ProductoResponse> listarProductos(UUID tenantId) {
        return productoRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                .stream()
                .map(this::toProductoResponse)
                .toList();
    }

    // ─── Crear Producto ───────────────────────────────────────────────────────

    /**
     * Crea un producto con sus variantes y, opcionalmente, inicializa el stock
     * de cada variante en la sucursal indicada.
     *
     * <p>La operación es completamente atómica: cualquier fallo revierte todo.</p>
     *
     * @param tenantId UUID del tenant autenticado
     * @param request  payload con nombre, descripción, categoría y variantes
     * @return {@link ProductoResponse} con el producto y variantes persistidos
     * @throws ResponseStatusException 400 si se supera el límite de productos del plan
     * @throws ResponseStatusException 409 si algún SKU ya existe en el tenant
     */
    @Auditable(modulo = "CATALOGO", accion = "CREAR_PRODUCTO", descripcion = "Creación de nuevo producto en catálogo")
    @Transactional
    public ProductoResponse crearProducto(UUID tenantId, ProductoCreateRequest request) {

        // 1. Resolver Tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // 2. Candado SaaS — validar cuota de productos
        //    limiteProductos = -1 significa ILIMITADO (Plan Business): no bloquear.
        if (tenant.getPlanSaaS() != null) {
            Integer limiteProductos = tenant.getPlanSaaS().getLimiteProductos();
            if (limiteProductos != null && limiteProductos > 0) {
                long productosActuales = productoRepository.countByTenantIdAndActivoTrue(tenantId);
                if (productosActuales >= limiteProductos) {
                    throw new BadRequestException(
                            "Has alcanzado el límite máximo de productos de tu plan ("
                            + limiteProductos + "). Actualiza tu suscripción para ampliar tu catálogo.");
                }
            }
        }

        // 3. Validar unicidad de SKUs dentro del tenant
        for (VarianteCreateRequest v : request.variantes()) {
            varianteProductoRepository.findBySkuAndTenantId(v.sku(), tenantId).ifPresent(existing -> {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "El SKU '" + v.sku() + "' ya está registrado en este tenant.");
            });
        }

        // 4. Resolver Categoría (opcional)
        Categoria categoria = null;
        if (request.categoriaId() != null) {
            categoria = categoriaRepository.findByIdAndTenantId(request.categoriaId(), tenantId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Categoría no encontrada o no pertenece al tenant."));
        }

        // 5. Crear Producto
        Producto producto = new Producto();
        producto.setTenant(tenant);
        producto.setCategoria(categoria);
        producto.setNombre(request.nombre());
        producto.setDescripcion(request.descripcion());
        producto.setImagenUrl(request.imagenUrl() != null && !request.imagenUrl().isBlank() ? request.imagenUrl().trim() : null);
        producto.setActivo(true);
        Producto productoSaved = productoRepository.save(producto);

        // 6. Crear Variantes e inicializar Stock si corresponde
        for (VarianteCreateRequest vReq : request.variantes()) {
            VarianteProducto variante = new VarianteProducto();
            variante.setTenant(tenant);
            variante.setProducto(productoSaved);
            variante.setSku(vReq.sku());
            variante.setNombreVariante(vReq.nombreVariante());
            variante.setPrecio(vReq.precio());
            variante.setCosto(vReq.costo() != null ? vReq.costo() : BigDecimal.ZERO);
            variante.setProveedorReferencia(vReq.proveedorReferencia());
            variante.setActivo(true);
            VarianteProducto varianteSaved = varianteProductoRepository.save(variante);

            // Inicializar stock si se especificó una sucursal y stock > 0
            if (vReq.getSucursalEfectiva() != null
                    && vReq.stockInicial() != null
                    && vReq.stockInicial() > 0) {

                Sucursal sucursal = sucursalRepository
                        .findByIdAndTenantId(vReq.getSucursalEfectiva(), tenantId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Sucursal '" + vReq.getSucursalEfectiva()
                                + "' no encontrada o no pertenece al tenant."));

                StockSucursal stock = new StockSucursal();
                stock.setTenant(tenant);
                stock.setSucursal(sucursal);
                stock.setVarianteProducto(varianteSaved);
                stock.setStockFisico(vReq.stockInicial());
                stock.setStockReservado(0);
                stock.setStockMinimo(5);
                stockSucursalRepository.save(stock);

                kardexService.registrarMovimiento(
                        tenant,
                        sucursal,
                        varianteSaved,
                        null,
                        "ENTRADA_MANUAL",
                        vReq.stockInicial(),
                        0,
                        vReq.stockInicial(),
                        "STOCK-INICIAL",
                        "Carga inicial de stock al registrar variante"
                );
            }
        }

        // 7. Recargar producto con variantes para la respuesta
        Producto productoFinal = productoRepository.findByIdAndTenantId(productoSaved.getId(), tenantId)
                .orElse(productoSaved);

        return toProductoResponse(productoFinal);
    }

    // ─── Actualizar Producto ──────────────────────────────────────────────────

    /**
     * Actualiza los datos descriptivos de un producto existente (nombre,
     * descripción y categoría). No modifica variantes ni stock.
     *
     * @param tenantId   UUID del tenant autenticado
     * @param productoId UUID del producto a actualizar
     * @param request    payload con los nuevos datos descriptivos
     * @return {@link ProductoResponse} actualizado con sus variantes
     * @throws ResponseStatusException 404 si el producto no existe en el tenant
     * @throws ResponseStatusException 404 si la categoría no existe en el tenant
     */
    @Auditable(modulo = "CATALOGO", accion = "ACTUALIZAR_PRODUCTO", descripcion = "Actualización de producto")
    @Transactional
    public ProductoResponse actualizarProducto(UUID tenantId, UUID productoId, ProductoUpdateRequest request) {

        Producto producto = productoRepository.findByIdAndTenantId(productoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado o no pertenece al tenant."));

        // Resolver nueva categoría (null = desasociar)
        Categoria categoria = null;
        if (request.categoriaId() != null) {
            categoria = categoriaRepository.findByIdAndTenantId(request.categoriaId(), tenantId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Categoría no encontrada o no pertenece al tenant."));
        }

        producto.setNombre(request.nombre());
        producto.setDescripcion(request.descripcion());
        producto.setCategoria(categoria);
        producto.setImagenUrl(request.imagenUrl() != null && !request.imagenUrl().isBlank() ? request.imagenUrl().trim() : null);

        Producto updated = productoRepository.save(producto);
        return toProductoResponse(updated);
    }

    // ─── Toggle Activo / Inactivo ─────────────────────────────────────────────

    /**
     * Alterna el estado activo/inactivo de un producto (baja lógica).
     * No elimina datos ni variantes, preservando la integridad referencial.
     *
     * @param tenantId   UUID del tenant autenticado
     * @param productoId UUID del producto a alternar
     * @return {@link ProductoResponse} con el nuevo estado
     * @throws ResponseStatusException 404 si el producto no existe en el tenant
     */
    @Auditable(modulo = "CATALOGO", accion = "TOGGLE_PRODUCTO", descripcion = "Cambio de estado de producto")
    @Transactional
    public ProductoResponse toggleActivoProducto(UUID tenantId, UUID productoId) {

        Producto producto = productoRepository.findByIdAndTenantId(productoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado o no pertenece al tenant."));

        producto.setActivo(!producto.getActivo());
        Producto updated = productoRepository.save(producto);
        return toProductoResponse(updated);
    }

    // ─── Agregar Variante Adicional ───────────────────────────────────────────

    /**
     * Agrega una nueva variante a un producto existente, evitando duplicar
     * el producto base. Opcionalmente crea el registro de stock inicial.
     *
     * @param tenantId   UUID del tenant autenticado
     * @param productoId UUID del producto padre
     * @param req        payload con los datos de la nueva variante
     * @return {@link VarianteResponse} de la variante persistida
     * @throws ResponseStatusException 404 si el producto no existe en el tenant
     * @throws ResponseStatusException 409 si el SKU ya está registrado en el tenant
     * @throws ResponseStatusException 404 si la sucursal no existe en el tenant
     */
    @Auditable(modulo = "CATALOGO", accion = "CREAR_VARIANTE", descripcion = "Creación de variante de producto")
    @Transactional
    public VarianteResponse agregarVariante(UUID tenantId, UUID productoId, VarianteAdicionalRequest req) {

        // 1. Verificar que el producto existe en el tenant
        Producto producto = productoRepository.findByIdAndTenantId(productoId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado o no pertenece al tenant."));

        // 2. Validar unicidad de SKU en el tenant
        varianteProductoRepository.findBySkuAndTenantId(req.sku(), tenantId).ifPresent(existing -> {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El SKU '" + req.sku() + "' ya está registrado en este tenant.");
        });

        // 3. Resolver Tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // 4. Crear la variante
        VarianteProducto variante = new VarianteProducto();
        variante.setTenant(tenant);
        variante.setProducto(producto);
        variante.setSku(req.sku());
        variante.setNombreVariante(req.nombreVariante());
        variante.setPrecio(req.precio());
        variante.setCosto(req.costo() != null ? req.costo() : BigDecimal.ZERO);
        variante.setProveedorReferencia(req.proveedorReferencia());
        variante.setActivo(true);
        VarianteProducto varianteSaved = varianteProductoRepository.save(variante);

        // 5. Inicializar stock si se especificó
        if (req.stockInicial() != null && req.stockInicial() > 0 && req.sucursalId() != null) {
            Sucursal sucursal = sucursalRepository.findByIdAndTenantId(req.sucursalId(), tenantId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Sucursal '" + req.sucursalId() + "' no encontrada o no pertenece al tenant."));

            StockSucursal stock = new StockSucursal();
            stock.setTenant(tenant);
            stock.setSucursal(sucursal);
            stock.setVarianteProducto(varianteSaved);
            stock.setStockFisico(req.stockInicial());
            stock.setStockReservado(0);
            stock.setStockMinimo(5);
            stockSucursalRepository.save(stock);

            kardexService.registrarMovimiento(
                    tenant,
                    sucursal,
                    varianteSaved,
                    null,
                    "ENTRADA_MANUAL",
                    req.stockInicial(),
                    0,
                    req.stockInicial(),
                    "STOCK-INICIAL",
                    "Carga inicial de stock al registrar variante"
            );
        }

        return toVarianteResponse(varianteSaved);
    }

    // ─── Actualizar Variante ──────────────────────────────────────────────────

    /**
     * Actualiza los datos comerciales de una variante de producto existente.
     * Solo modifica nombre de variante, precio y estado activo; el SKU es estrictamente inmutable.
     *
     * @param tenantId   UUID del tenant autenticado
     * @param varianteId UUID de la variante a actualizar
     * @param request    payload con los nuevos datos comerciales
     * @return {@link VarianteResponse} con la variante actualizada
     * @throws ResponseStatusException 404 si la variante no existe o no pertenece al tenant
     */
    @Transactional
    public VarianteResponse actualizarVariante(UUID tenantId, UUID varianteId, VarianteUpdateRequest request) {
        return actualizarVariante(tenantId, null, varianteId, request);
    }

    /**
     * Actualiza los datos comerciales de una variante de producto existente, verificando
     * opcionalmente la coherencia con el producto padre indicado.
     *
     * @param tenantId   UUID del tenant autenticado
     * @param productoId UUID del producto padre (opcional, validado si se proporciona)
     * @param varianteId UUID de la variante a actualizar
     * @param request    payload con los nuevos datos comerciales
     * @return {@link VarianteResponse} con la variante actualizada
     * @throws ResponseStatusException 404 si la variante no existe, no pertenece al tenant o no corresponde al producto
     */
    @Auditable(modulo = "CATALOGO", accion = "ACTUALIZAR_VARIANTE", descripcion = "Actualización de variante de producto")
    @Transactional
    public VarianteResponse actualizarVariante(UUID tenantId, UUID productoId, UUID varianteId, VarianteUpdateRequest request) {

        // 1. Verificar que la variante existe y pertenece al tenant (aislamiento multi-tenant estricto)
        VarianteProducto variante = varianteProductoRepository.findById(varianteId)
                .filter(v -> v.getTenant().getId().equals(tenantId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Variante no encontrada o no pertenece al tenant."));

        // 2. Si se especificó productoId, validar coherencia jerárquica
        if (productoId != null && !variante.getProducto().getId().equals(productoId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "La variante no pertenece al producto especificado.");
        }

        // 3. Actualizar campos comerciales (inmutabilidad estricta del SKU)
        variante.setNombreVariante(request.nombreVariante());
        variante.setPrecio(request.precio());
        variante.setCosto(request.costo() != null ? request.costo() : BigDecimal.ZERO);
        variante.setProveedorReferencia(request.proveedorReferencia() != null ? request.proveedorReferencia().trim() : null);
        variante.setActivo(request.activo());

        VarianteProducto updated = varianteProductoRepository.save(variante);
        return toVarianteResponse(updated);
    }

    // ─── Ajustar Stock ────────────────────────────────────────────────────────

    /**
     * Ajusta el stock físico y el stock mínimo de una variante en una sucursal
     * concreta. Si el registro de stock no existe y {@code nuevoStockFisico >= 0},
     * lo crea automáticamente (upsert).
     *
     * <p>Regla de coherencia: el stock físico no puede quedar por debajo del
     * stock reservado existente ({@code chk_stock_coherencia}).</p>
     *
     * @param tenantId   UUID del tenant autenticado
     * @param varianteId UUID de la variante de producto
     * @param sucursalId ID de la sucursal
     * @param req        payload con el nuevo stock físico y mínimo
     * @return {@link StockResponse} con el estado actualizado
     * @throws ResponseStatusException 404 si la variante o la sucursal no pertenecen al tenant
     * @throws ResponseStatusException 400 si el nuevo stock físico sería menor al reservado
     */
    @Transactional
    public StockResponse ajustarStock(UUID tenantId, UUID varianteId, Integer sucursalId, AjusteStockRequest req) {
        return ajustarStock(tenantId, varianteId, sucursalId, req, null);
    }

    /**
     * Ajusta el stock físico y el stock mínimo de una variante en una sucursal
     * concreta y registra el movimiento correspondiente en el Kardex.
     */
    @Auditable(modulo = "INVENTARIO", accion = "AJUSTAR_STOCK", descripcion = "Ajuste de stock en inventario")
    @Transactional
    public StockResponse ajustarStock(UUID tenantId, UUID varianteId, Integer sucursalId, AjusteStockRequest req, Usuario usuario) {

        // 1. Verificar que la variante existe en el tenant
        VarianteProducto variante = varianteProductoRepository.findById(varianteId)
                .filter(v -> v.getTenant().getId().equals(tenantId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Variante no encontrada o no pertenece al tenant."));

        // 2. Verificar que la sucursal existe en el tenant
        Sucursal sucursal = sucursalRepository.findByIdAndTenantId(sucursalId, tenantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Sucursal no encontrada o no pertenece al tenant."));

        // 3. Resolver Tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tenant no encontrado."));

        // 4. Buscar o crear el registro de stock (upsert con bloqueo pesimista)
        StockSucursal stockSucursal = stockSucursalRepository
                .findBySucursalAndVarianteForUpdate(sucursalId, varianteId, tenantId)
                .orElse(null);

        int stockAnterior = (stockSucursal != null) ? stockSucursal.getStockFisico() : 0;

        if (stockSucursal == null) {
            // No existe aún: crear un nuevo registro
            stockSucursal = new StockSucursal();
            stockSucursal.setTenant(tenant);
            stockSucursal.setSucursal(sucursal);
            stockSucursal.setVarianteProducto(variante);
            stockSucursal.setStockReservado(0);
            stockSucursal.setStockMinimo(req.stockMinimo());
        } else {
            // Existe: validar coherencia (chk_stock_coherencia)
            if (req.nuevoStockFisico() < stockSucursal.getStockReservado()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El stock físico (" + req.nuevoStockFisico()
                        + ") no puede ser menor al stock reservado ("
                        + stockSucursal.getStockReservado() + ").");
            }
        }

        stockSucursal.setStockFisico(req.nuevoStockFisico());
        stockSucursal.setStockMinimo(req.stockMinimo());
        StockSucursal saved = stockSucursalRepository.save(stockSucursal);

        int delta = req.nuevoStockFisico() - stockAnterior;
        if (delta != 0) {
            String tipoMovimiento = delta > 0 ? "ENTRADA_MANUAL" : "SALIDA_MANUAL";
            int cantidad = Math.abs(delta);
            String motivo = "Ajuste manual de stock (" + (delta > 0 ? "+" : "") + delta + " un.)";
            kardexService.registrarMovimiento(
                    tenant,
                    sucursal,
                    variante,
                    usuario,
                    tipoMovimiento,
                    cantidad,
                    stockAnterior,
                    req.nuevoStockFisico(),
                    "AJUSTE-MANUAL",
                    motivo
            );
        }

        return toStockResponse(saved);
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private ProductoResponse toProductoResponse(Producto p) {
        List<VarianteResponse> variantes = varianteProductoRepository
                .findByProductoIdAndTenantId(p.getId(), p.getTenant().getId())
                .stream()
                .map(this::toVarianteResponse)
                .toList();

        return new ProductoResponse(
                p.getId(),
                p.getTenant().getId(),
                p.getCategoria() != null ? p.getCategoria().getId() : null,
                p.getNombre(),
                p.getDescripcion(),
                p.getImagenUrl(),
                p.getActivo(),
                variantes,
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    private VarianteResponse toVarianteResponse(VarianteProducto v) {
        List<StockResponse> stocks = stockSucursalRepository
                .findByVarianteProductoIdAndTenantId(v.getId(), v.getTenant().getId())
                .stream()
                .map(this::toStockResponse)
                .toList();

        return new VarianteResponse(
                v.getId(),
                v.getProducto().getId(),
                v.getSku(),
                v.getNombreVariante(),
                v.getPrecio(),
                v.getCosto() != null ? v.getCosto() : BigDecimal.ZERO,
                v.getProveedorReferencia(),
                v.getActivo(),
                stocks,
                v.getCreatedAt(),
                v.getUpdatedAt()
        );
    }

    private StockResponse toStockResponse(StockSucursal s) {
        return new StockResponse(
                s.getId(),
                s.getSucursal().getId(),
                s.getVarianteProducto().getId(),
                s.getStockFisico(),
                s.getStockReservado(),
                s.getStockDisponible(),
                s.getStockMinimo(),
                s.getUpdatedAt()
        );
    }

    // ─── Subida de Imagen de Producto ─────────────────────────────────────────

    /**
     * Sube y valida una imagen de producto para el tenant autenticado.
     * Solo acepta formatos PNG, JPG y JPEG (máximo 5 MB).
     *
     * @param tenantId UUID del tenant
     * @param archivo  archivo multipart enviado por el usuario
     * @return {@link ImagenUploadResponse} con la URL relativa servible
     */
    public ImagenUploadResponse subirImagenProducto(UUID tenantId, MultipartFile archivo) {
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tenant no válido en contexto de seguridad.");
        }
        if (archivo == null || archivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo de imagen es obligatorio.");
        }

        long maxBytes = 5 * 1024 * 1024L; // 5 MB
        if (archivo.getSize() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen excede el tamaño máximo permitido de 5 MB.");
        }

        String originalFilename = archivo.getOriginalFilename() != null ? archivo.getOriginalFilename().toLowerCase() : "";
        if (!originalFilename.endsWith(".png") && !originalFilename.endsWith(".jpg") && !originalFilename.endsWith(".jpeg")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Formato no permitido. Solo se aceptan imágenes PNG, JPG y JPEG.");
        }

        String extension = validarTipoRealImagenPngJpg(archivo);

        String uniqueFileName = "prod_" + UUID.randomUUID() + "." + extension;
        Path tenantUploadDir = Paths.get("uploads", tenantId.toString());

        try {
            if (!Files.exists(tenantUploadDir)) {
                Files.createDirectories(tenantUploadDir);
            }

            Path destino = tenantUploadDir.resolve(uniqueFileName);
            Files.copy(archivo.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);

            String relativeUrl = "/uploads/" + tenantId + "/" + uniqueFileName;
            return ImagenUploadResponse.builder()
                    .url(relativeUrl)
                    .fileName(archivo.getOriginalFilename())
                    .size(archivo.getSize())
                    .contentType(archivo.getContentType())
                    .build();
        } catch (IOException e) {
            log.error("Error al guardar imagen de producto en disco: {}", e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error al almacenar la imagen en el servidor.");
        }
    }

    /**
     * Valida el tipo real de la imagen examinando sus magic bytes.
     * Soporta estrictamente PNG y JPG/JPEG.
     */
    private String validarTipoRealImagenPngJpg(MultipartFile archivo) {
        byte[] magicBytes = new byte[8];
        try (InputStream is = archivo.getInputStream()) {
            int read = is.read(magicBytes, 0, 8);
            if (read < 3) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Archivo corrupto o demasiado pequeño.");
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer la imagen para verificar su tipo.");
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((magicBytes[0] & 0xFF) == 0x89 && (magicBytes[1] & 0xFF) == 0x50 &&
            (magicBytes[2] & 0xFF) == 0x4E && (magicBytes[3] & 0xFF) == 0x47) {
            return "png";
        }

        // JPEG/JPG: FF D8 FF
        if ((magicBytes[0] & 0xFF) == 0xFF && (magicBytes[1] & 0xFF) == 0xD8 && (magicBytes[2] & 0xFF) == 0xFF) {
            return "jpg";
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo no es una imagen válida en formato PNG, JPG o JPEG.");
    }
}
