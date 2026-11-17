package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.importacion.*;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import com.saas.crm.security.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Servicio transaccional y optimizado para la validación (dry run) e importación
 * masiva de datos multi-tenant mediante archivos CSV unificados.
 *
 * <p>Aislamiento estricto: El {@code tenantId} se obtiene EXCLUSIVAMENTE de
 * {@link TenantContext#getTenantId()}. Si el archivo CSV incluye columnas de tenant,
 * son ignoradas completamente.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportacionMasivaService {

    private static final long MAX_FILE_SIZE_BYTES = 20 * 1024 * 1024L; // 20 MB
    private static final int BATCH_SIZE = 500;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final String[] CSV_HEADERS = {
            "entidad", "ref", "ref_padre", "ref_categoria", "ref_cliente", "ref_vendedor",
            "ref_venta", "ref_producto", "nombre", "descripcion", "sku", "precio", "costo",
            "stock", "ci_nit", "email", "telefono", "cargo", "salario", "fecha", "numero_pedido",
            "total", "monto", "estado", "metodo_pago", "canal_origen", "cantidad",
            "precio_unitario", "subtotal", "activo"
    };

    private static final Set<String> ENTIDADES_SOPORTADAS = Set.of(
            "CATEGORIA", "PRODUCTO", "CLIENTE", "VENDEDOR", "VENTA", "DETALLE_VENTA", "REEMBOLSO"
    );

    @PersistenceContext
    private final EntityManager entityManager;

    private final TenantRepository tenantRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final SucursalRepository sucursalRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository pedidoDetalleRepository;
    private final PagoRepository pagoRepository;
    private final ImportacionAuditoriaRepository importacionAuditoriaRepository;
    private final AuditoriaService auditoriaService;
    private final PasswordEncoder passwordEncoder;

    // ─────────────────────────────────────────────────────────────────────────────
    // 1. DESCARGA DE PLANTILLA CSV
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Genera una plantilla CSV con encabezados estándar y filas de ejemplo comentadas
     * para cada una de las entidades soportadas.
     */
    public byte[] generarPlantillaCsv() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             CSVPrinter csvPrinter = new CSVPrinter(writer, CSVFormat.DEFAULT.builder().setHeader(CSV_HEADERS).build())) {

            // Fila 1: Categoría Raíz
            csvPrinter.printRecord(
                    "CATEGORIA", "CAT-ELEC", "", "", "", "", "", "",
                    "Electrónica y Computación", "Equipos, accesorios y componentes tecnológicos",
                    "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "true"
            );

            // Fila 2: Subcategoría
            csvPrinter.printRecord(
                    "CATEGORIA", "CAT-AUDIO", "CAT-ELEC", "", "", "", "", "",
                    "Audio y Auriculares", "Dispositivos de sonido y parlantes",
                    "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "true"
            );

            // Fila 3: Producto
            csvPrinter.printRecord(
                    "PRODUCTO", "PROD-AURIC", "", "CAT-AUDIO", "", "", "", "",
                    "Auriculares Inalámbricos Pro", "Cancelación activa de ruido y bluetooth 5.3",
                    "SKU-AUR-001", "89.99", "45.00", "50", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "true"
            );

            // Fila 4: Cliente
            csvPrinter.printRecord(
                    "CLIENTE", "CLI-001", "", "", "", "", "", "",
                    "Empresa Soluciones SRL", "", "", "", "", "",
                    "NIT-987654321", "contacto@solucionessrl.com", "+591 71234567", "", "", "1990-06-15",
                    "", "", "", "", "", "", "", "", "", "true"
            );

            // Fila 5: Vendedor (Usuario Comercial)
            csvPrinter.printRecord(
                    "VENDEDOR", "VEN-001", "", "", "", "", "", "",
                    "Mariana Rojas Flores", "", "", "", "", "",
                    "", "mariana.rojas@empresa.com", "+591 70123456", "Vendedora Senior", "3500.00", "",
                    "", "", "", "", "", "", "", "", "", "true"
            );

            // Fila 6: Venta (Pedido)
            csvPrinter.printRecord(
                    "VENTA", "VTA-001", "", "", "CLI-001", "VEN-001", "", "",
                    "", "", "", "", "", "", "", "", "", "", "", "2026-11-15 10:30:00",
                    "PED-2026-0001", "179.98", "", "COMPLETADO", "EFECTIVO", "POS",
                    "", "", "", "true"
            );

            // Fila 7: Detalle de Venta
            csvPrinter.printRecord(
                    "DETALLE_VENTA", "DET-001", "", "", "", "", "VTA-001", "PROD-AURIC",
                    "", "", "SKU-AUR-001", "", "45.00", "", "", "", "", "", "", "",
                    "", "", "", "", "", "", "2", "89.99", "179.98", "true"
            );

            // Fila 8: Reembolso
            csvPrinter.printRecord(
                    "REEMBOLSO", "REM-001", "", "", "", "", "VTA-001", "",
                    "", "", "", "", "", "", "", "", "", "", "", "2026-11-15 15:45:00",
                    "", "", "89.99", "REEMBOLSADO", "EFECTIVO", "",
                    "", "", "", "true"
            );

            csvPrinter.flush();
            return out.toByteArray();
        } catch (IOException e) {
            log.error("Error al generar plantilla CSV: {}", e.getMessage(), e);
            throw new RuntimeException("No fue posible generar la plantilla CSV.", e);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 2. VALIDACIÓN (MODO SIMULACIÓN / DRY RUN)
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Procesa el archivo CSV en modo simulación (Dry Run):
     * Valida estructura, obligatoriedad, formatos, duplicados y dependencias referenciales
     * sin persistir ningún dato en la base de datos.
     */
    @Transactional(readOnly = true)
    public ValidacionImportacionResponse validarArchivoCsv(MultipartFile archivo) {
        UUID tenantId = obtenerTenantIdRequerido();
        validarArchivoMetadata(archivo);

        List<FilaCsvParseada> filas = parsearFilas(archivo);
        List<ErrorImportacionDTO> errores = new ArrayList<>();
        List<AdvertenciaImportacionDTO> advertencias = new ArrayList<>();
        Map<String, Integer> filasPorEntidad = new LinkedHashMap<>();

        for (String ent : ENTIDADES_SOPORTADAS) {
            filasPorEntidad.put(ent, 0);
        }

        // Conjuntos para detección de duplicados en el propio archivo
        Set<String> declaredCategoriaRefs = new HashSet<>();
        Set<String> declaredProductoRefs = new HashSet<>();
        Set<String> declaredClienteRefs = new HashSet<>();
        Set<String> declaredVendedorRefs = new HashSet<>();
        Set<String> declaredVentaRefs = new HashSet<>();
        Set<String> declaredSkus = new HashSet<>();
        Set<String> declaredVendedorEmails = new HashSet<>();
        Set<String> declaredClienteCiNits = new HashSet<>();
        Set<String> declaredNumeroPedidos = new HashSet<>();

        // Fase 1: Validación de formato por fila y registro de referencias
        for (FilaCsvParseada f : filas) {
            String entidad = f.entidad().toUpperCase().trim();
            if (!ENTIDADES_SOPORTADAS.contains(entidad)) {
                errores.add(new ErrorImportacionDTO(f.numeroFila(), entidad, "entidad",
                        "Tipo de entidad no soportado. Valores válidos: " + String.join(", ", ENTIDADES_SOPORTADAS)));
                continue;
            }

            filasPorEntidad.put(entidad, filasPorEntidad.getOrDefault(entidad, 0) + 1);

            switch (entidad) {
                case "CATEGORIA" -> validarFilaCategoria(f, errores, declaredCategoriaRefs);
                case "PRODUCTO" -> validarFilaProducto(f, errores, advertencias, declaredProductoRefs, declaredSkus, tenantId);
                case "CLIENTE" -> validarFilaCliente(f, errores, declaredClienteRefs, declaredClienteCiNits);
                case "VENDEDOR" -> validarFilaVendedor(f, errores, advertencias, declaredVendedorRefs, declaredVendedorEmails);
                case "VENTA" -> validarFilaVenta(f, errores, declaredVentaRefs, declaredNumeroPedidos);
                case "DETALLE_VENTA" -> validarFilaDetalleVenta(f, errores);
                case "REEMBOLSO" -> validarFilaReembolso(f, errores);
            }
        }

        // Fase 2: Validación de Integridad Referencial cruzada entre filas del archivo o BD existente
        for (FilaCsvParseada f : filas) {
            String entidad = f.entidad().toUpperCase().trim();
            switch (entidad) {
                case "CATEGORIA" -> {
                    if (f.refPadre() != null && !f.refPadre().isBlank()) {
                        if (!declaredCategoriaRefs.contains(f.refPadre())) {
                            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CATEGORIA", "ref_padre",
                                    "La categoría padre con ref '" + f.refPadre() + "' no está declarada en el archivo."));
                        }
                    }
                }
                case "PRODUCTO" -> {
                    if (f.refCategoria() != null && !f.refCategoria().isBlank()) {
                        if (!declaredCategoriaRefs.contains(f.refCategoria())) {
                            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "ref_categoria",
                                    "La categoría con ref '" + f.refCategoria() + "' referenciada por el producto no está declarada en el archivo."));
                        }
                    }
                }
                case "VENTA" -> {
                    if (f.refCliente() != null && !f.refCliente().isBlank()) {
                        if (!declaredClienteRefs.contains(f.refCliente())) {
                            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "ref_cliente",
                                    "El cliente con ref '" + f.refCliente() + "' referenciado en la venta no está declarado en el archivo."));
                        }
                    }
                    if (f.refVendedor() != null && !f.refVendedor().isBlank()) {
                        if (!declaredVendedorRefs.contains(f.refVendedor())) {
                            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "ref_vendedor",
                                    "El vendedor con ref '" + f.refVendedor() + "' referenciado en la venta no está declarado en el archivo."));
                        }
                    }
                }
                case "DETALLE_VENTA" -> {
                    if (f.refVenta() == null || f.refVenta().isBlank() || !declaredVentaRefs.contains(f.refVenta())) {
                        errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "ref_venta",
                                "La venta con ref '" + f.refVenta() + "' no está declarada en el archivo."));
                    }
                    if (f.refProducto() == null || f.refProducto().isBlank() || !declaredProductoRefs.contains(f.refProducto())) {
                        errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "ref_producto",
                                "El producto con ref '" + f.refProducto() + "' no está declarado en el archivo."));
                    }
                }
                case "REEMBOLSO" -> {
                    if (f.refVenta() == null || f.refVenta().isBlank() || !declaredVentaRefs.contains(f.refVenta())) {
                        errores.add(new ErrorImportacionDTO(f.numeroFila(), "REEMBOLSO", "ref_venta",
                                "La venta con ref '" + f.refVenta() + "' objeto del reembolso no está declarada en el archivo."));
                    }
                }
            }
        }

        // Inspección de datos existentes del tenant
        long catCount = categoriaRepository.countByTenantId(tenantId);
        long prodCount = productoRepository.countByTenantId(tenantId);
        long cliCount = clienteRepository.countByTenantId(tenantId);
        long pedCount = pedidoRepository.countByTenantId(tenantId);
        boolean tieneDatos = (catCount + prodCount + cliCount + pedCount) > 0;

        Map<String, Long> resumenExistentes = Map.of(
                "CATEGORIA", catCount,
                "PRODUCTO", prodCount,
                "CLIENTE", cliCount,
                "VENTA", pedCount
        );

        return ValidacionImportacionResponse.builder()
                .valido(errores.isEmpty())
                .totalFilas(filas.size())
                .filasPorEntidad(filasPorEntidad)
                .errores(errores)
                .advertencias(advertencias)
                .tieneDatosExistentes(tieneDatos)
                .resumenDatosExistentes(resumenExistentes)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 3. EJECUCIÓN REAL DE IMPORTACIÓN
    // ─────────────────────────────────────────────────────────────────────────────

    /**
     * Ejecuta la importación en UNA ÚNICA TRANSACCIÓN con rollback completo si ocurre algún fallo.
     * Soporta modos "AGREGAR" o "REEMPLAZAR" (borra datos previos del tenant actual de forma aislada).
     */
    @Transactional(rollbackFor = Exception.class)
    public ResultadoImportacionResponse ejecutarImportacion(MultipartFile archivo, String modo) {
        long inicioMs = System.currentTimeMillis();
        UUID tenantId = obtenerTenantIdRequerido();
        UUID usuarioId = TenantContext.getUserId();

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("El tenant actual no fue encontrado en la base de datos."));

        validarArchivoMetadata(archivo);
        String modoNormalizado = (modo != null && modo.equalsIgnoreCase("REEMPLAZAR")) ? "REEMPLAZAR" : "AGREGAR";

        // 1. Simulación preliminar estricta: si hay errores no se ejecuta
        ValidacionImportacionResponse validacion = validarArchivoCsv(archivo);
        if (!validacion.isValido()) {
            throw new BadRequestException("El archivo contiene " + validacion.getErrores().size()
                    + " errores de validación. Corrija los datos antes de importar.");
        }

        // 2. Si es REEMPLAZAR, purgar datos previos del tenant en orden inverso de dependencias
        if ("REEMPLAZAR".equals(modoNormalizado)) {
            purgarDatosTenant(tenantId);
        }

        // 3. Obtener o crear la sucursal predeterminada para el inventario de este tenant
        Sucursal sucursalPredeterminada = obtenerOCrearSucursalPredeterminada(tenant);
        List<Sucursal> todasSucursales = sucursalRepository.findByTenantIdOrderByNombreAsc(tenant.getId())
                .stream()
                .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                .toList();
        if (todasSucursales.isEmpty()) {
            todasSucursales = List.of(sucursalPredeterminada);
        }

        List<FilaCsvParseada> filas = parsearFilas(archivo);
        Map<String, Integer> resumenConteo = new LinkedHashMap<>();
        for (String ent : ENTIDADES_SOPORTADAS) {
            resumenConteo.put(ent, 0);
        }

        // Mapas de traducción: CSV ref -> Entidad persistida en BD
        Map<String, Categoria> mapCategorias = new HashMap<>();
        Map<String, Producto> mapProductos = new HashMap<>();
        Map<String, VarianteProducto> mapVariantes = new HashMap<>();
        Map<String, Cliente> mapClientes = new HashMap<>();
        Map<String, Usuario> mapVendedores = new HashMap<>();
        Map<String, Pedido> mapPedidos = new HashMap<>();

        // Paso 3.1: Importar Categorías (primero raíces, luego subcategorías)
        List<FilaCsvParseada> filasCategorias = filas.stream()
                .filter(f -> "CATEGORIA".equalsIgnoreCase(f.entidad()))
                .toList();

        // Ordenar categorías: primero las que no tienen ref_padre
        List<FilaCsvParseada> catRaices = filasCategorias.stream()
                .filter(f -> f.refPadre() == null || f.refPadre().isBlank())
                .toList();
        List<FilaCsvParseada> catHijas = filasCategorias.stream()
                .filter(f -> f.refPadre() != null && !f.refPadre().isBlank())
                .toList();

        int batchCounter = 0;
        for (FilaCsvParseada f : catRaices) {
            Categoria cat = new Categoria();
            cat.setTenant(tenant);
            cat.setNombre(f.nombre());
            cat.setDescripcion(f.descripcion());
            cat.setActivo(f.activo() != null ? f.activo() : true);
            entityManager.persist(cat);
            mapCategorias.put(f.ref(), cat);
            resumenConteo.put("CATEGORIA", resumenConteo.get("CATEGORIA") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        for (FilaCsvParseada f : catHijas) {
            Categoria padre = mapCategorias.get(f.refPadre());
            Categoria cat = new Categoria();
            cat.setTenant(tenant);
            cat.setNombre(f.nombre());
            cat.setDescripcion(f.descripcion());
            cat.setCategoriaPadre(padre);
            cat.setActivo(f.activo() != null ? f.activo() : true);
            entityManager.persist(cat);
            mapCategorias.put(f.ref(), cat);
            resumenConteo.put("CATEGORIA", resumenConteo.get("CATEGORIA") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Paso 3.2: Importar Productos y Variantes
        List<FilaCsvParseada> filasProductos = filas.stream()
                .filter(f -> "PRODUCTO".equalsIgnoreCase(f.entidad()))
                .toList();

        for (FilaCsvParseada f : filasProductos) {
            Categoria cat = f.refCategoria() != null ? mapCategorias.get(f.refCategoria()) : null;

            Producto prod = new Producto();
            prod.setTenant(tenant);
            prod.setCategoria(cat);
            prod.setNombre(f.nombre());
            prod.setDescripcion(f.descripcion());
            prod.setActivo(f.activo() != null ? f.activo() : true);
            entityManager.persist(prod);

            VarianteProducto variante = new VarianteProducto();
            variante.setTenant(tenant);
            variante.setProducto(prod);
            variante.setSku(f.sku());
            variante.setNombreVariante("Estándar");
            variante.setPrecio(f.precio() != null ? f.precio() : BigDecimal.ZERO);
            variante.setCosto(f.costo() != null ? f.costo() : BigDecimal.ZERO);
            variante.setActivo(true);
            entityManager.persist(variante);

            // Crear registros de stock físico para todas las sucursales activas del tenant
            for (Sucursal suc : todasSucursales) {
                int stockInicial = (suc.getId().equals(sucursalPredeterminada.getId()) && f.stock() != null && f.stock() > 0)
                        ? f.stock()
                        : 0;
                StockSucursal stock = new StockSucursal();
                stock.setTenant(tenant);
                stock.setSucursal(suc);
                stock.setVarianteProducto(variante);
                stock.setStockFisico(stockInicial);
                stock.setStockReservado(0);
                stock.setStockMinimo(5);
                entityManager.persist(stock);
            }

            mapProductos.put(f.ref(), prod);
            mapVariantes.put(f.ref(), variante);
            if (f.sku() != null) {
                mapVariantes.put(f.sku(), variante);
            }
            resumenConteo.put("PRODUCTO", resumenConteo.get("PRODUCTO") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Paso 3.3: Importar Clientes
        List<FilaCsvParseada> filasClientes = filas.stream()
                .filter(f -> "CLIENTE".equalsIgnoreCase(f.entidad()))
                .toList();

        for (FilaCsvParseada f : filasClientes) {
            Cliente cli = new Cliente();
            cli.setTenant(tenant);
            cli.setRazonSocialONombre(f.nombre());
            cli.setCiNit(f.ciNit());
            cli.setEmail(f.email());
            cli.setTelefono(f.telefono());
            if (f.fecha() != null && !f.fecha().isBlank()) {
                try {
                    cli.setFechaNacimiento(LocalDate.parse(f.fecha().trim()));
                } catch (DateTimeParseException ignored) {
                }
            }
            cli.setClvAcumulado(BigDecimal.ZERO);
            cli.setActivo(f.activo() != null ? f.activo() : true);
            entityManager.persist(cli);
            mapClientes.put(f.ref(), cli);
            resumenConteo.put("CLIENTE", resumenConteo.get("CLIENTE") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Paso 3.4: Importar Vendedores (Usuarios)
        List<FilaCsvParseada> filasVendedores = filas.stream()
                .filter(f -> "VENDEDOR".equalsIgnoreCase(f.entidad()))
                .toList();

        Rol rolVendedor = rolRepository.findByNombre("ROLE_VENDEDOR")
                .or(() -> rolRepository.findByTenantIdAndNombre(tenantId, "ROLE_VENDEDOR"))
                .orElse(null);

        for (FilaCsvParseada f : filasVendedores) {
            // Verificar si el usuario ya existe en este tenant o globalmente
            Usuario usuario = usuarioRepository.findByEmail(f.email().toLowerCase().trim()).orElse(null);
            if (usuario == null) {
                usuario = new Usuario();
                usuario.setTenant(tenant);
                usuario.setRol(rolVendedor);
                usuario.setNombreCompleto(f.nombre());
                usuario.setEmail(f.email().toLowerCase().trim());
                usuario.setPasswordHash(passwordEncoder.encode("Vendedor123*"));
                usuario.setTipoUsuario("VENDEDOR");
                usuario.setActivo(f.activo() != null ? f.activo() : true);
                usuario.setTelefono(f.telefono());
                usuario.setCargo(f.cargo() != null ? f.cargo() : "Vendedor Comercial");
                usuario.setSalario(f.salario() != null ? f.salario() : BigDecimal.ZERO);
                usuario.setSucursal(sucursalPredeterminada);
                entityManager.persist(usuario);
            }
            mapVendedores.put(f.ref(), usuario);
            resumenConteo.put("VENDEDOR", resumenConteo.get("VENDEDOR") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Paso 3.5: Importar Ventas (Pedidos)
        List<FilaCsvParseada> filasVentas = filas.stream()
                .filter(f -> "VENTA".equalsIgnoreCase(f.entidad()))
                .toList();

        for (FilaCsvParseada f : filasVentas) {
            Cliente cliente = f.refCliente() != null ? mapClientes.get(f.refCliente()) : null;
            Usuario vendedor = f.refVendedor() != null ? mapVendedores.get(f.refVendedor()) : null;

            Pedido pedido = new Pedido();
            pedido.setTenant(tenant);
            pedido.setCliente(cliente);
            pedido.setVendedor(vendedor);
            pedido.setSucursal(sucursalPredeterminada);
            pedido.setNumeroPedido(f.numeroPedido() != null && !f.numeroPedido().isBlank()
                    ? f.numeroPedido()
                    : "PED-" + System.currentTimeMillis() + "-" + (int) (Math.random() * 900 + 100));
            pedido.setTotal(f.total() != null ? f.total() : BigDecimal.ZERO);
            pedido.setEstado(f.estado() != null && !f.estado().isBlank() ? f.estado().toUpperCase().trim() : "COMPLETADO");
            pedido.setMetodoPago(f.metodoPago() != null && !f.metodoPago().isBlank() ? f.metodoPago().toUpperCase().trim() : "EFECTIVO");
            pedido.setCanalOrigen(f.canalOrigen() != null && !f.canalOrigen().isBlank() ? f.canalOrigen().toUpperCase().trim() : "POS");

            if (f.fecha() != null && !f.fecha().isBlank()) {
                LocalDateTime ldt = parsearFechaHora(f.fecha());
                if (ldt != null) {
                    pedido.setCreatedAt(ldt);
                }
            }

            entityManager.persist(pedido);
            mapPedidos.put(f.ref(), pedido);
            resumenConteo.put("VENTA", resumenConteo.get("VENTA") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Paso 3.6: Importar Detalle de Ventas
        List<FilaCsvParseada> filasDetalles = filas.stream()
                .filter(f -> "DETALLE_VENTA".equalsIgnoreCase(f.entidad()))
                .toList();

        Map<Pedido, BigDecimal> recalculoTotales = new HashMap<>();

        for (FilaCsvParseada f : filasDetalles) {
            Pedido pedido = mapPedidos.get(f.refVenta());
            Producto prod = mapProductos.get(f.refProducto());
            VarianteProducto variante = mapVariantes.get(f.refProducto());
            if (variante == null && f.sku() != null) {
                variante = mapVariantes.get(f.sku());
            }

            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setProducto(prod);
            detalle.setVariante(variante);
            detalle.setCantidad(f.cantidad() != null ? f.cantidad() : 1);
            detalle.setPrecioUnitario(f.precioUnitario() != null
                    ? f.precioUnitario()
                    : (variante != null ? variante.getPrecio() : BigDecimal.ZERO));
            detalle.setCostoUnitarioSnapshot(f.costo() != null
                    ? f.costo()
                    : (variante != null ? variante.getCosto() : BigDecimal.ZERO));
            detalle.setSubtotal(f.subtotal() != null
                    ? f.subtotal()
                    : detalle.getPrecioUnitario().multiply(BigDecimal.valueOf(detalle.getCantidad())));

            entityManager.persist(detalle);
            resumenConteo.put("DETALLE_VENTA", resumenConteo.get("DETALLE_VENTA") + 1);

            if (pedido != null) {
                recalculoTotales.put(pedido, recalculoTotales.getOrDefault(pedido, BigDecimal.ZERO).add(detalle.getSubtotal()));
            }

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        // Actualizar total de pedidos si no venía especificado en la fila de VENTA
        recalculoTotales.forEach((ped, totalCalculado) -> {
            if (ped.getTotal() == null || ped.getTotal().compareTo(BigDecimal.ZERO) == 0) {
                ped.setTotal(totalCalculado);
                entityManager.merge(ped);
            }
        });
        entityManager.flush();

        // Paso 3.7: Importar Reembolsos
        List<FilaCsvParseada> filasReembolsos = filas.stream()
                .filter(f -> "REEMBOLSO".equalsIgnoreCase(f.entidad()))
                .toList();

        for (FilaCsvParseada f : filasReembolsos) {
            Pedido pedido = mapPedidos.get(f.refVenta());

            Pago pagoReembolso = new Pago();
            pagoReembolso.setTenant(tenant);
            pagoReembolso.setPedido(pedido);
            pagoReembolso.setMonto(f.monto() != null ? f.monto() : BigDecimal.ZERO);
            pagoReembolso.setMetodoPago(f.metodoPago() != null && !f.metodoPago().isBlank() ? f.metodoPago() : "EFECTIVO");
            pagoReembolso.setEstado("REEMBOLSADO");
            pagoReembolso.setTransaccionId("REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());

            if (f.fecha() != null && !f.fecha().isBlank()) {
                LocalDateTime ldt = parsearFechaHora(f.fecha());
                if (ldt != null) {
                    pagoReembolso.setCreatedAt(ldt);
                }
            }

            entityManager.persist(pagoReembolso);

            if (pedido != null) {
                pedido.setEstado("REEMBOLSADO");
                entityManager.merge(pedido);
            }

            resumenConteo.put("REEMBOLSO", resumenConteo.get("REEMBOLSO") + 1);

            if (++batchCounter % BATCH_SIZE == 0) {
                entityManager.flush();
                entityManager.clear();
            }
        }
        entityManager.flush();

        long tiempoTotalMs = System.currentTimeMillis() - inicioMs;
        int totalProcesado = filas.size();

        String resumenStr = String.format(
                "Se importaron %d categorías, %d productos, %d clientes, %d vendedores, %d ventas, %d detalles de venta y %d reembolsos.",
                resumenConteo.get("CATEGORIA"),
                resumenConteo.get("PRODUCTO"),
                resumenConteo.get("CLIENTE"),
                resumenConteo.get("VENDEDOR"),
                resumenConteo.get("VENTA"),
                resumenConteo.get("DETALLE_VENTA"),
                resumenConteo.get("REEMBOLSO")
        );

        // 4. Registro en tabla de auditoría dedicada
        ImportacionAuditoria auditoria = ImportacionAuditoria.builder()
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .nombreArchivo(archivo.getOriginalFilename() != null ? archivo.getOriginalFilename() : "datos.csv")
                .tamanoBytes(archivo.getSize())
                .modo(modoNormalizado)
                .resultado("EXITOSA")
                .totalFilas(totalProcesado)
                .resumenDetalle(resumenStr)
                .fechaHora(LocalDateTime.now())
                .build();
        importacionAuditoriaRepository.save(auditoria);

        // 5. Registro en bitácora general de auditoría
        auditoriaService.registrarEvento(
                tenantId,
                usuarioId,
                "IMPORTAR_CSV",
                "CATALOGO_IMPORTACION",
                "Importación masiva completada exitosamente (" + modoNormalizado + "): " + resumenStr,
                "127.0.0.1"
        );

        log.info("Importación masiva finalizada para tenant {} en {} ms: {}", tenantId, tiempoTotalMs, resumenStr);

        return ResultadoImportacionResponse.builder()
                .exito(true)
                .mensaje(resumenStr)
                .totalProcesado(totalProcesado)
                .resumenPorEntidad(resumenConteo)
                .tiempoMs(tiempoTotalMs)
                .modo(modoNormalizado)
                .build();
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // MÉTODOS AUXILIARES Y VALIDACIONES
    // ─────────────────────────────────────────────────────────────────────────────

    private UUID obtenerTenantIdRequerido() {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("No se encontró un Tenant activo en la sesión del usuario.");
        }
        return tenantId;
    }

    private void validarArchivoMetadata(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new BadRequestException("Debe seleccionar un archivo CSV para importar.");
        }
        if (archivo.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("El archivo excede el límite máximo permitido de 20 MB.");
        }
        String originalFilename = archivo.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase().endsWith(".csv")) {
            throw new BadRequestException("El archivo debe tener extensión .csv obligatoriamente.");
        }
    }

    private Sucursal obtenerOCrearSucursalPredeterminada(Tenant tenant) {
        return sucursalRepository.findByTenantIdOrderByNombreAsc(tenant.getId())
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    Sucursal nueva = new Sucursal();
                    nueva.setTenant(tenant);
                    nueva.setNombre("Casa Central / Sucursal Principal");
                    nueva.setDireccion("Oficina Principal");
                    nueva.setTelefono("+591 2 2000000");
                    nueva.setActivo(true);
                    return sucursalRepository.save(nueva);
                });
    }

    /**
     * Elimina todos los datos transaccionales del tenant de forma aislada y controlada.
     * NUNCA toca a los usuarios administradores ni el registro del propio Tenant.
     */
    private void purgarDatosTenant(UUID tenantId) {
        log.warn("Iniciando purga total de datos para tenant {} (Modo REEMPLAZAR)", tenantId);

        // 1. Pagos asociados a pedidos del tenant
        entityManager.createQuery("DELETE FROM Pago p WHERE p.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 2. Detalle de pedidos
        entityManager.createQuery("DELETE FROM PedidoDetalle pd WHERE pd.pedido.id IN (SELECT p.id FROM Pedido p WHERE p.tenant.id = :tenantId)")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 3. Envíos logísticos
        entityManager.createQuery("DELETE FROM Envio e WHERE e.pedido.id IN (SELECT p.id FROM Pedido p WHERE p.tenant.id = :tenantId)")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 4. Pedidos (ventas)
        entityManager.createQuery("DELETE FROM Pedido p WHERE p.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 5. Movimientos inventario kardex
        entityManager.createQuery("DELETE FROM MovimientoInventario m WHERE m.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 6. Stock de variantes en sucursales
        entityManager.createQuery("DELETE FROM StockSucursal s WHERE s.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 7. Variantes de producto
        entityManager.createQuery("DELETE FROM VarianteProducto v WHERE v.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 8. Productos
        entityManager.createQuery("DELETE FROM Producto p WHERE p.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 9. Categorías: romper referencias jerárquicas primero
        entityManager.createQuery("UPDATE Categoria c SET c.categoriaPadre = null WHERE c.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();
        entityManager.createQuery("DELETE FROM Categoria c WHERE c.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 10. Clientes
        entityManager.createQuery("DELETE FROM Cliente c WHERE c.tenant.id = :tenantId")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        // 11. Vendedores del equipo comercial (NUNCA el administrador de empresa)
        entityManager.createQuery("DELETE FROM Usuario u WHERE u.tenant.id = :tenantId AND u.rol.nombre = 'ROLE_VENDEDOR'")
                .setParameter("tenantId", tenantId)
                .executeUpdate();

        entityManager.flush();
        entityManager.clear();
        log.info("Purga de datos completada exitosamente para tenant {}", tenantId);
    }

    private List<FilaCsvParseada> parsearFilas(MultipartFile archivo) {
        List<FilaCsvParseada> lista = new ArrayList<>();
        try (InputStream is = archivo.getInputStream();
             Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreHeaderCase(true)
                     .setTrim(true)
                     .setAllowMissingColumnNames(true)
                     .build()
                     .parse(reader)) {

            for (CSVRecord record : parser) {
                int numFila = (int) record.getRecordNumber() + 1; // 1-based con header en 1
                String entidad = getCol(record, "entidad");
                if (entidad == null || entidad.isBlank()) {
                    continue; // Fila vacía
                }

                lista.add(new FilaCsvParseada(
                        numFila,
                        entidad,
                        getCol(record, "ref"),
                        getCol(record, "ref_padre"),
                        getCol(record, "ref_categoria"),
                        getCol(record, "ref_cliente"),
                        getCol(record, "ref_vendedor"),
                        getCol(record, "ref_venta"),
                        getCol(record, "ref_producto"),
                        getCol(record, "nombre"),
                        getCol(record, "descripcion"),
                        getCol(record, "sku"),
                        parseBigDecimal(getCol(record, "precio")),
                        parseBigDecimal(getCol(record, "costo")),
                        parseInteger(getCol(record, "stock")),
                        getCol(record, "ci_nit"),
                        getCol(record, "email"),
                        getCol(record, "telefono"),
                        getCol(record, "cargo"),
                        parseBigDecimal(getCol(record, "salario")),
                        getCol(record, "fecha"),
                        getCol(record, "numero_pedido"),
                        parseBigDecimal(getCol(record, "total")),
                        parseBigDecimal(getCol(record, "monto")),
                        getCol(record, "estado"),
                        getCol(record, "metodo_pago"),
                        getCol(record, "canal_origen"),
                        parseInteger(getCol(record, "cantidad")),
                        parseBigDecimal(getCol(record, "precio_unitario")),
                        parseBigDecimal(getCol(record, "subtotal")),
                        parseBoolean(getCol(record, "activo"))
                ));
            }
        } catch (IOException e) {
            throw new BadRequestException("No fue posible leer el archivo CSV: " + e.getMessage());
        }
        return lista;
    }

    private String getCol(CSVRecord record, String colName) {
        try {
            if (!record.isMapped(colName)) {
                return null;
            }
            String val = record.get(colName);
            return (val == null || val.isBlank()) ? null : val.trim();
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            return null;
        }
    }

    private BigDecimal parseBigDecimal(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return new BigDecimal(val.replace(",", ".").trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Integer parseInteger(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Boolean parseBoolean(String val) {
        if (val == null || val.isBlank()) return null;
        String v = val.trim().toLowerCase();
        return "true".equals(v) || "1".equals(v) || "si".equals(v) || "s".equals(v);
    }

    private LocalDateTime parsearFechaHora(String str) {
        if (str == null || str.isBlank()) return null;
        String s = str.trim();
        List<DateTimeFormatter> formatters = List.of(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
                DateTimeFormatter.ISO_LOCAL_DATE_TIME,
                DateTimeFormatter.ISO_LOCAL_DATE
        );
        for (DateTimeFormatter fmt : formatters) {
            try {
                if (s.length() <= 10) {
                    return LocalDate.parse(s, fmt).atStartOfDay();
                }
                return LocalDateTime.parse(s, fmt);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    // ── Validaciones específicas por entidad ──────────────────────────────────

    private void validarFilaCategoria(FilaCsvParseada f, List<ErrorImportacionDTO> errores, Set<String> declaredCategoriaRefs) {
        if (f.ref() == null || f.ref().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CATEGORIA", "ref", "La columna 'ref' es obligatoria para CATEGORIA."));
        } else if (!declaredCategoriaRefs.add(f.ref())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CATEGORIA", "ref", "Referencia duplicada en el archivo: '" + f.ref() + "'."));
        }
        if (f.nombre() == null || f.nombre().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CATEGORIA", "nombre", "El nombre de la categoría es obligatorio."));
        } else if (f.nombre().length() > 100) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CATEGORIA", "nombre", "El nombre de la categoría no debe exceder 100 caracteres."));
        }
    }

    private void validarFilaProducto(FilaCsvParseada f, List<ErrorImportacionDTO> errores,
                                     List<AdvertenciaImportacionDTO> advertencias,
                                     Set<String> declaredProductoRefs, Set<String> declaredSkus, UUID tenantId) {
        if (f.ref() == null || f.ref().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "ref", "La columna 'ref' es obligatoria para PRODUCTO."));
        } else if (!declaredProductoRefs.add(f.ref())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "ref", "Referencia duplicada en el archivo: '" + f.ref() + "'."));
        }
        if (f.nombre() == null || f.nombre().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "nombre", "El nombre del producto es obligatorio."));
        } else if (f.nombre().length() > 150) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "nombre", "El nombre del producto no debe exceder 150 caracteres."));
        }
        if (f.sku() == null || f.sku().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "sku", "El SKU del producto es obligatorio."));
        } else {
            if (!declaredSkus.add(f.sku())) {
                errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "sku", "SKU duplicado en el archivo: '" + f.sku() + "'."));
            } else if (varianteProductoRepository.findBySkuAndTenantId(f.sku(), tenantId).isPresent()) {
                advertencias.add(new AdvertenciaImportacionDTO(f.numeroFila(), "PRODUCTO",
                        "El SKU '" + f.sku() + "' ya existe en su tienda. En modo Agregar generará conflicto de unicidad."));
            }
        }
        if (f.precio() == null) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "precio", "El precio del producto es obligatorio y numérico."));
        } else if (f.precio().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "precio", "El precio del producto no puede ser negativo."));
        }
        if (f.costo() != null && f.costo().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "costo", "El costo del producto no puede ser negativo."));
        }
        if (f.stock() != null && f.stock() < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "PRODUCTO", "stock", "El stock inicial no puede ser negativo."));
        }
    }

    private void validarFilaCliente(FilaCsvParseada f, List<ErrorImportacionDTO> errores,
                                    Set<String> declaredClienteRefs, Set<String> declaredClienteCiNits) {
        if (f.ref() == null || f.ref().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "ref", "La columna 'ref' es obligatoria para CLIENTE."));
        } else if (!declaredClienteRefs.add(f.ref())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "ref", "Referencia duplicada en el archivo: '" + f.ref() + "'."));
        }
        if (f.nombre() == null || f.nombre().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "nombre", "El nombre o razón social del cliente es obligatorio."));
        }
        if (f.ciNit() == null || f.ciNit().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "ci_nit", "El CI o NIT del cliente es obligatorio."));
        } else if (!declaredClienteCiNits.add(f.ciNit())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "ci_nit", "CI/NIT duplicado en el archivo: '" + f.ciNit() + "'."));
        }
        if (f.email() != null && !f.email().isBlank() && !EMAIL_PATTERN.matcher(f.email()).matches()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "CLIENTE", "email", "Formato de correo electrónico no válido: '" + f.email() + "'."));
        }
    }

    private void validarFilaVendedor(FilaCsvParseada f, List<ErrorImportacionDTO> errores,
                                     List<AdvertenciaImportacionDTO> advertencias,
                                     Set<String> declaredVendedorRefs, Set<String> declaredVendedorEmails) {
        if (f.ref() == null || f.ref().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "ref", "La columna 'ref' es obligatoria para VENDEDOR."));
        } else if (!declaredVendedorRefs.add(f.ref())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "ref", "Referencia duplicada en el archivo: '" + f.ref() + "'."));
        }
        if (f.nombre() == null || f.nombre().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "nombre", "El nombre completo del vendedor es obligatorio."));
        }
        if (f.email() == null || f.email().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "email", "El correo electrónico del vendedor es obligatorio."));
        } else if (!EMAIL_PATTERN.matcher(f.email()).matches()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "email", "Formato de email inválido: '" + f.email() + "'."));
        } else if (!declaredVendedorEmails.add(f.email().toLowerCase().trim())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "email", "Email de vendedor duplicado en el archivo: '" + f.email() + "'."));
        } else if (usuarioRepository.existsByEmail(f.email().toLowerCase().trim())) {
            advertencias.add(new AdvertenciaImportacionDTO(f.numeroFila(), "VENDEDOR",
                    "El correo '" + f.email() + "' ya está registrado en el sistema. Se reutilizará el usuario existente."));
        }
        if (f.salario() != null && f.salario().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENDEDOR", "salario", "El salario no puede ser negativo."));
        }
    }

    private void validarFilaVenta(FilaCsvParseada f, List<ErrorImportacionDTO> errores,
                                  Set<String> declaredVentaRefs, Set<String> declaredNumeroPedidos) {
        if (f.ref() == null || f.ref().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "ref", "La columna 'ref' es obligatoria para VENTA."));
        } else if (!declaredVentaRefs.add(f.ref())) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "ref", "Referencia de venta duplicada en el archivo: '" + f.ref() + "'."));
        }
        if (f.refCliente() == null || f.refCliente().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "ref_cliente", "La referencia 'ref_cliente' es obligatoria para la venta."));
        }
        if (f.numeroPedido() != null && !f.numeroPedido().isBlank()) {
            if (!declaredNumeroPedidos.add(f.numeroPedido())) {
                errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "numero_pedido", "Número de pedido duplicado en el archivo: '" + f.numeroPedido() + "'."));
            }
        }
        if (f.total() != null && f.total().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "VENTA", "total", "El total de la venta no puede ser negativo."));
        }
    }

    private void validarFilaDetalleVenta(FilaCsvParseada f, List<ErrorImportacionDTO> errores) {
        if (f.refVenta() == null || f.refVenta().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "ref_venta", "La columna 'ref_venta' es obligatoria."));
        }
        if (f.refProducto() == null || f.refProducto().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "ref_producto", "La columna 'ref_producto' es obligatoria."));
        }
        if (f.cantidad() == null || f.cantidad() <= 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "cantidad", "La cantidad debe ser un número entero mayor a 0."));
        }
        if (f.precioUnitario() != null && f.precioUnitario().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "precio_unitario", "El precio unitario no puede ser negativo."));
        }
        if (f.subtotal() != null && f.subtotal().compareTo(BigDecimal.ZERO) < 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "DETALLE_VENTA", "subtotal", "El subtotal no puede ser negativo."));
        }
    }

    private void validarFilaReembolso(FilaCsvParseada f, List<ErrorImportacionDTO> errores) {
        if (f.refVenta() == null || f.refVenta().isBlank()) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "REEMBOLSO", "ref_venta", "La columna 'ref_venta' es obligatoria para el reembolso."));
        }
        if (f.monto() == null || f.monto().compareTo(BigDecimal.ZERO) <= 0) {
            errores.add(new ErrorImportacionDTO(f.numeroFila(), "REEMBOLSO", "monto", "El monto del reembolso debe ser un valor positivo mayor a 0."));
        }
    }

    // ── Registro interno inmutable para mapear filas parseadas ────────────────
    private record FilaCsvParseada(
            int numeroFila,
            String entidad,
            String ref,
            String refPadre,
            String refCategoria,
            String refCliente,
            String refVendedor,
            String refVenta,
            String refProducto,
            String nombre,
            String descripcion,
            String sku,
            BigDecimal precio,
            BigDecimal costo,
            Integer stock,
            String ciNit,
            String email,
            String telefono,
            String cargo,
            BigDecimal salario,
            String fecha,
            String numeroPedido,
            BigDecimal total,
            BigDecimal monto,
            String estado,
            String metodoPago,
            String canalOrigen,
            Integer cantidad,
            BigDecimal precioUnitario,
            BigDecimal subtotal,
            Boolean activo
    ) {}
}
