package com.saas.crm.service.demo;

import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.demo.DemoDataResponse;
import com.saas.crm.repository.UsuarioRepository;
import com.saas.crm.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Servicio de alto rendimiento para generación sintética y limpieza en lote
 * de 5,000+ registros de prueba multi-tenant (ventas, pedidos, clientes, leads).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DemoDataGeneratorService {

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final UsuarioRepository usuarioRepository;

    private static final String[] NOMBRES = {
            "Carlos", "María", "Juan", "Ana", "Luis", "Patricia", "Jorge", "Laura",
            "Fernando", "Sofía", "Diego", "Valeria", "Roberto", "Camila", "Andrés",
            "Gabriela", "Ricardo", "Daniela", "Mateo", "Lucía", "Alejandro",
            "Elena", "Eduardo", "Esteban", "Emilia", "Enrique", "Ernesto", "Esther", "Elias"
    };

    private static final String[] APELLIDOS = {
            "Gómez", "Rodríguez", "Pérez", "Fernández", "López", "Gutiérrez", "Morales",
            "Mendoza", "Suárez", "Vargas", "Castillo", "Flores", "Ramos", "Mamani",
            "Torres", "Paz", "Rojas", "Navarro", "Acosta", "Salazar", "Reyes"
    };

    private static final String[] EMPRESAS = {
            "Corporación Andina SRL", "Soluciones Digitales S.A.", "Distribuidora San Martín",
            "Importadora Global Bo", "Inversiones del Oriente", "Comercializadora Illimani",
            "Consultores del Valle", "Logística Transcontinental", "Agroindustrias del Sur",
            "Tecnología Integral SRL", "Servicios Petroleros Bo", "Textiles Modernos S.A.",
            "Constructora Bicentenario", "Farmacéutica Altiplano", "Suministros Mineros SRL",
            "Empresas Unidas S.A.", "Electro Andina SRL", "Energía y Redes Bo"
    };

    private static final String[] METODOS_PAGO = {"QR", "TRANSFERENCIA", "TARJETA", "EFECTIVO"};
    private static final String[] CANALES = {"POS", "WEB"};
    private static final String[] ESTADOS_LEAD = {"NUEVO", "CONTACTADO", "CALIFICADO", "CONVERTIDO", "DESCALIFICADO"};

    /**
     * Genera en lote un volumen masivo de datos demo (~5,000 pedidos + detalles + clientes + leads).
     */
    @Transactional
    public DemoDataResponse generarDatosDemo(int cantidadPedidos) {
        long inicio = System.currentTimeMillis();
        UUID tenantId = resolverTenantId();

        int totalPedidos = Math.max(100, Math.min(cantidadPedidos, 20000));
        log.info("Iniciando generación de datos demo para tenant {}: {} pedidos", tenantId, totalPedidos);

        Random random = new Random(42); // Semilla fija para reproducibilidad controlada

        // 1. Asegurar catálogo base y sucursales
        List<Integer> sucursales = asegurarSucursales(tenantId);
        List<UUID> vendedores = asegurarVendedores(tenantId);
        List<ProductoVarianteRef> catalogo = asegurarCatalogo(tenantId);

        // 2. Generar Clientes Demo (~700 clientes)
        int cantidadClientes = Math.min(800, Math.max(150, totalPedidos / 7));
        List<UUID> clientes = generarClientesDemo(tenantId, cantidadClientes, random);

        // 3. Generar Leads Demo (~1,200 prospectos)
        int cantidadLeads = Math.min(1500, Math.max(300, totalPedidos / 4));
        int leadsGenerados = generarLeadsDemo(tenantId, cantidadLeads, vendedores, random);

        // 4. Generar 5,000 Pedidos y sus Líneas de Detalle
        List<PedidoDemo> pedidos = new ArrayList<>(totalPedidos);
        LocalDateTime ahora = LocalDateTime.now();

        for (int i = 1; i <= totalPedidos; i++) {
            UUID pedidoId = UUID.randomUUID();
            UUID clienteId = clientes.get(random.nextInt(clientes.size()));
            Integer sucursalId = sucursales.get(random.nextInt(sucursales.size()));
            UUID vendedorId = vendedores.isEmpty() ? null : vendedores.get(random.nextInt(vendedores.size()));

            String numeroPedido = String.format("DEMO-PED-%05d", i);

            // Distribución de fechas en los últimos 180 días (con sesgo hacia semanas recientes)
            double r = random.nextDouble();
            int diasAtras = (int) Math.round(Math.pow(r, 1.8) * 180);
            int hora = 8 + random.nextInt(12);
            int minuto = random.nextInt(60);
            LocalDateTime fecha = ahora.minusDays(diasAtras).withHour(hora).withMinute(minuto);

            String metodoPago = METODOS_PAGO[random.nextInt(METODOS_PAGO.length)];
            String canal = CANALES[random.nextInt(CANALES.length)];

            // Estado (92% COMPLETADO, 5% PENDIENTE, 3% CANCELADO)
            int rndEstado = random.nextInt(100);
            String estado = (rndEstado < 92) ? "COMPLETADO" : (rndEstado < 97 ? "PENDIENTE_PAGO" : "CANCELADO");

            // Generar entre 1 y 4 detalles para el pedido
            int numItems = 1 + random.nextInt(3);
            List<DetalleDemo> detalles = new ArrayList<>(numItems);
            BigDecimal totalPedido = BigDecimal.ZERO;

            Set<UUID> productosUsados = new HashSet<>();
            for (int d = 0; d < numItems; d++) {
                ProductoVarianteRef prod = catalogo.get(random.nextInt(catalogo.size()));
                if (productosUsados.contains(prod.varianteId())) {
                    continue;
                }
                productosUsados.add(prod.varianteId());

                int cantidad = 1 + random.nextInt(4);
                BigDecimal subtotal = prod.precio().multiply(BigDecimal.valueOf(cantidad));
                totalPedido = totalPedido.add(subtotal);

                detalles.add(new DetalleDemo(
                        pedidoId,
                        prod.productoId(),
                        prod.varianteId(),
                        cantidad,
                        prod.precio(),
                        subtotal,
                        prod.costo()
                ));
            }

            pedidos.add(new PedidoDemo(
                    pedidoId,
                    tenantId,
                    clienteId,
                    sucursalId,
                    vendedorId,
                    numeroPedido,
                    totalPedido,
                    estado,
                    fecha,
                    metodoPago,
                    canal,
                    detalles
            ));
        }

        // 5. Inserción Batch de Pedidos
        insertarPedidosBatch(pedidos);

        // 6. Inserción Batch de Detalles
        List<DetalleDemo> todosDetalles = pedidos.stream()
                .flatMap(p -> p.detalles().stream())
                .toList();
        insertarDetallesBatch(todosDetalles);

        // 7. Actualizar CLV Acumulado en Clientes
        actualizarClvClientes(tenantId);

        long duracion = System.currentTimeMillis() - inicio;
        log.info("Datos demo completados exitosamente: {} pedidos, {} detalles en {} ms",
                pedidos.size(), todosDetalles.size(), duracion);

        return new DemoDataResponse(
                pedidos.size(),
                todosDetalles.size(),
                clientes.size(),
                leadsGenerados,
                duracion,
                "Se generaron exitosamente " + pedidos.size() + " pedidos, "
                        + todosDetalles.size() + " líneas de detalle, "
                        + clientes.size() + " clientes y "
                        + leadsGenerados + " prospectos CRM."
        );
    }

    /**
     * Limpia y elimina todos los datos generados por el modo de demostración para el tenant activo.
     */
    @Transactional
    public Map<String, Object> limpiarDatosDemo() {
        UUID tenantId = resolverTenantId();
        log.info("Eliminando datos demo para tenant {}", tenantId);

        String sqlDeleteDetalles = """
            DELETE FROM pedido_detalle
            WHERE pedido_id IN (
                SELECT id FROM pedido
                WHERE tenant_id = :tenantId AND numero_pedido LIKE 'DEMO-%'
            );
        """;
        int detallesBorrados = namedJdbcTemplate.update(sqlDeleteDetalles, Map.of("tenantId", tenantId));

        String sqlDeletePedidos = """
            DELETE FROM pedido
            WHERE tenant_id = :tenantId AND numero_pedido LIKE 'DEMO-%';
        """;
        int pedidosBorrados = namedJdbcTemplate.update(sqlDeletePedidos, Map.of("tenantId", tenantId));

        String sqlDeleteLeads = """
            DELETE FROM lead
            WHERE tenant_id = :tenantId AND nombre LIKE '[DEMO]%';
        """;
        int leadsBorrados = namedJdbcTemplate.update(sqlDeleteLeads, Map.of("tenantId", tenantId));

        String sqlDeleteClientes = """
            DELETE FROM cliente
            WHERE tenant_id = :tenantId AND (razon_social_o_nombre LIKE '[DEMO]%' OR email LIKE '%@demo-saas.com');
        """;
        int clientesBorrados = namedJdbcTemplate.update(sqlDeleteClientes, Map.of("tenantId", tenantId));

        actualizarClvClientes(tenantId);

        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("pedidosEliminados", pedidosBorrados);
        resultado.put("detallesEliminados", detallesBorrados);
        resultado.put("leadsEliminados", leadsBorrados);
        resultado.put("clientesEliminados", clientesBorrados);
        resultado.put("mensaje", "Datos demo eliminados exitosamente del tenant.");

        return resultado;
    }

    // ─── MÉTODOS AUXILIARES DE GENERACIÓN EN LOTE ─────────────────────────────

    private List<UUID> generarClientesDemo(UUID tenantId, int cantidad, Random random) {
        List<UUID> ids = new ArrayList<>(cantidad);
        List<Object[]> batchParams = new ArrayList<>(cantidad);

        for (int i = 0; i < cantidad; i++) {
            UUID id = UUID.randomUUID();
            ids.add(id);

            String razonSocial;
            if (i % 3 == 0) {
                razonSocial = EMPRESAS[random.nextInt(EMPRESAS.length)];
            } else {
                razonSocial = NOMBRES[random.nextInt(NOMBRES.length)] + " " + APELLIDOS[random.nextInt(APELLIDOS.length)];
            }

            String ciNit = String.valueOf(10000000 + random.nextInt(89999999));
            String email = "cliente" + i + "@demo-saas.com";
            String telefono = "+591 7" + (1000000 + random.nextInt(8999999));

            // Distribución realista de fechas de nacimiento
            int anio = 1965 + random.nextInt(38); // 1965 a 2003
            int mes;
            // Si el nombre o razón social empieza con 'E', asegurar una buena probabilidad de nacer en Junio (mes 6)
            if (razonSocial.startsWith("E") && random.nextBoolean()) {
                mes = 6;
            } else {
                mes = 1 + random.nextInt(12);
            }
            int dia = 1 + random.nextInt(28);
            Date fechaNacimiento = Date.valueOf(LocalDate.of(anio, mes, dia));

            batchParams.add(new Object[]{
                    id, tenantId, razonSocial, ciNit, email, telefono, fechaNacimiento, Boolean.TRUE
            });
        }

        String sql = """
            INSERT INTO cliente (id, tenant_id, razon_social_o_nombre, ci_nit, email, telefono, clv_acumulado, fecha_nacimiento, activo, created_at)
            VALUES (?, ?, ?, ?, ?, ?, 0.00, ?, ?, CURRENT_TIMESTAMP)
            ON CONFLICT DO NOTHING;
        """;

        jdbcTemplate.batchUpdate(sql, batchParams);
        return ids;
    }

    private int generarLeadsDemo(UUID tenantId, int cantidad, List<UUID> vendedores, Random random) {
        List<Object[]> batchParams = new ArrayList<>(cantidad);
        LocalDateTime ahora = LocalDateTime.now();

        for (int i = 0; i < cantidad; i++) {
            UUID id = UUID.randomUUID();
            UUID vendedorId = vendedores.isEmpty() ? null : vendedores.get(random.nextInt(vendedores.size()));
            String nombre = "[DEMO] " + NOMBRES[random.nextInt(NOMBRES.length)] + " " + APELLIDOS[random.nextInt(APELLIDOS.length)];
            String email = "lead" + i + "@demo-crm.bo";
            String telefono = "+591 6" + (1000000 + random.nextInt(8999999));
            String estado = ESTADOS_LEAD[random.nextInt(ESTADOS_LEAD.length)];
            int score = 10 + random.nextInt(90);
            int diasAtras = random.nextInt(90);
            Timestamp fecha = Timestamp.valueOf(ahora.minusDays(diasAtras));

            batchParams.add(new Object[]{
                    id, tenantId, vendedorId, nombre, email, telefono, estado, score, fecha
            });
        }

        String sql = """
            INSERT INTO lead (id, tenant_id, vendedor_id, nombre, email, telefono, estado, score, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT DO NOTHING;
        """;

        int[] results = jdbcTemplate.batchUpdate(sql, batchParams);
        return results.length;
    }

    private void insertarPedidosBatch(List<PedidoDemo> pedidos) {
        String sql = """
            INSERT INTO pedido (
                id, tenant_id, cliente_id, sucursal_id, vendedor_id,
                numero_pedido, total, estado, created_at, metodo_pago, canal_origen
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
        """;

        int batchSize = 1000;
        for (int i = 0; i < pedidos.size(); i += batchSize) {
            List<PedidoDemo> sub = pedidos.subList(i, Math.min(i + batchSize, pedidos.size()));
            jdbcTemplate.batchUpdate(sql, sub, sub.size(), (ps, p) -> {
                ps.setObject(1, p.id());
                ps.setObject(2, p.tenantId());
                ps.setObject(3, p.clienteId());
                if (p.sucursalId() != null) {
                    ps.setInt(4, p.sucursalId());
                } else {
                    ps.setNull(4, java.sql.Types.INTEGER);
                }
                ps.setObject(5, p.vendedorId());
                ps.setString(6, p.numeroPedido());
                ps.setBigDecimal(7, p.total());
                ps.setString(8, p.estado());
                ps.setTimestamp(9, Timestamp.valueOf(p.fecha()));
                ps.setString(10, p.metodoPago());
                ps.setString(11, p.canal());
            });
        }
    }

    private void insertarDetallesBatch(List<DetalleDemo> detalles) {
        String sql = """
            INSERT INTO pedido_detalle (
                pedido_id, producto_id, variante_id, cantidad,
                precio_unitario, subtotal, costo_unitario_snapshot
            ) VALUES (?, ?, ?, ?, ?, ?, ?);
        """;

        int batchSize = 2000;
        for (int i = 0; i < detalles.size(); i += batchSize) {
            List<DetalleDemo> sub = detalles.subList(i, Math.min(i + batchSize, detalles.size()));
            jdbcTemplate.batchUpdate(sql, sub, sub.size(), (ps, d) -> {
                ps.setObject(1, d.pedidoId());
                ps.setObject(2, d.productoId());
                ps.setObject(3, d.varianteId());
                ps.setInt(4, d.cantidad());
                ps.setBigDecimal(5, d.precioUnitario());
                ps.setBigDecimal(6, d.subtotal());
                ps.setBigDecimal(7, d.costoSnapshot());
            });
        }
    }

    private void actualizarClvClientes(UUID tenantId) {
        String sql = """
            UPDATE cliente c
            SET clv_acumulado = COALESCE(sub.total_comprado, 0.00)
            FROM (
                SELECT cliente_id, COALESCE(SUM(total), 0) AS total_comprado
                FROM pedido
                WHERE tenant_id = :tenantId AND estado != 'CANCELADO' AND cliente_id IS NOT NULL
                GROUP BY cliente_id
            ) sub
            WHERE c.id = sub.cliente_id AND c.tenant_id = :tenantId;
        """;
        namedJdbcTemplate.update(sql, Map.of("tenantId", tenantId));
    }

    private List<Integer> asegurarSucursales(UUID tenantId) {
        String sqlSelect = "SELECT id FROM sucursal WHERE tenant_id = :tenantId AND activo = TRUE";
        List<Integer> ids = namedJdbcTemplate.query(sqlSelect, Map.of("tenantId", tenantId),
                (rs, r) -> rs.getInt("id"));

        if (ids.isEmpty()) {
            List<String> nombres = List.of("Sucursal Principal", "Sucursal Zona Norte", "Sucursal Zona Sur");
            for (String n : nombres) {
                String sqlInsert = "INSERT INTO sucursal (tenant_id, nombre, direccion, activo) VALUES (?, ?, ?, TRUE) RETURNING id";
                Integer id = jdbcTemplate.queryForObject(sqlInsert, Integer.class, tenantId, n, "Av. Central 123");
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private List<UUID> asegurarVendedores(UUID tenantId) {
        String sql = "SELECT id FROM usuario WHERE tenant_id = :tenantId AND activo = TRUE";
        List<UUID> ids = namedJdbcTemplate.query(sql, Map.of("tenantId", tenantId),
                (rs, r) -> (UUID) rs.getObject("id"));
        if (ids.isEmpty()) {
            UUID current = TenantContext.getUserId();
            if (current != null) {
                ids.add(current);
            }
        }
        return ids;
    }

    private List<ProductoVarianteRef> asegurarCatalogo(UUID tenantId) {
        String sql = """
            SELECT p.id AS producto_id, v.id AS variante_id, v.precio, COALESCE(v.costo, ROUND(v.precio * 0.65, 2)) AS costo
            FROM producto p
            JOIN variante_producto v ON p.id = v.producto_id
            WHERE p.tenant_id = :tenantId AND p.activo = TRUE AND v.activo = TRUE;
        """;

        List<ProductoVarianteRef> catalogo = namedJdbcTemplate.query(sql, Map.of("tenantId", tenantId),
                (rs, r) -> new ProductoVarianteRef(
                        (UUID) rs.getObject("producto_id"),
                        (UUID) rs.getObject("variante_id"),
                        rs.getBigDecimal("precio"),
                        rs.getBigDecimal("costo")
                ));

        if (catalogo.isEmpty()) {
            // Sembrar productos de prueba si el catálogo está vacío
            UUID p1 = UUID.randomUUID();
            UUID v1 = UUID.randomUUID();
            UUID p2 = UUID.randomUUID();
            UUID v2 = UUID.randomUUID();
            UUID p3 = UUID.randomUUID();
            UUID v3 = UUID.randomUUID();
            UUID p4 = UUID.randomUUID();
            UUID v4 = UUID.randomUUID();

            jdbcTemplate.update("INSERT INTO producto (id, tenant_id, nombre, activo) VALUES (?, ?, ?, TRUE)",
                    p1, tenantId, "Laptop Pro 15 Ultra");
            jdbcTemplate.update("INSERT INTO variante_producto (id, tenant_id, producto_id, sku, nombre_variante, precio, costo, activo) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                    v1, tenantId, p1, "LAP-01", "Gris Espacial", new BigDecimal("1450.00"), new BigDecimal("950.00"));

            jdbcTemplate.update("INSERT INTO producto (id, tenant_id, nombre, activo) VALUES (?, ?, ?, TRUE)",
                    p2, tenantId, "Monitor Curvo 34 4K");
            jdbcTemplate.update("INSERT INTO variante_producto (id, tenant_id, producto_id, sku, nombre_variante, precio, costo, activo) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                    v2, tenantId, p2, "MON-01", "Negro", new BigDecimal("650.00"), new BigDecimal("420.00"));

            jdbcTemplate.update("INSERT INTO producto (id, tenant_id, nombre, activo) VALUES (?, ?, ?, TRUE)",
                    p3, tenantId, "Teclado Mecánico RGB");
            jdbcTemplate.update("INSERT INTO variante_producto (id, tenant_id, producto_id, sku, nombre_variante, precio, costo, activo) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                    v3, tenantId, p3, "TEC-01", "Blanco Switch Red", new BigDecimal("120.00"), new BigDecimal("70.00"));

            jdbcTemplate.update("INSERT INTO producto (id, tenant_id, nombre, activo) VALUES (?, ?, ?, TRUE)",
                    p4, tenantId, "Mouse Ergonómico Pro");
            jdbcTemplate.update("INSERT INTO variante_producto (id, tenant_id, producto_id, sku, nombre_variante, precio, costo, activo) VALUES (?, ?, ?, ?, ?, ?, ?, TRUE)",
                    v4, tenantId, p4, "MOU-01", "Grafito", new BigDecimal("75.00"), new BigDecimal("45.00"));

            catalogo.add(new ProductoVarianteRef(p1, v1, new BigDecimal("1450.00"), new BigDecimal("950.00")));
            catalogo.add(new ProductoVarianteRef(p2, v2, new BigDecimal("650.00"), new BigDecimal("420.00")));
            catalogo.add(new ProductoVarianteRef(p3, v3, new BigDecimal("120.00"), new BigDecimal("70.00")));
            catalogo.add(new ProductoVarianteRef(p4, v4, new BigDecimal("75.00"), new BigDecimal("45.00")));
        }

        return catalogo;
    }

    private UUID resolverTenantId() {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof Usuario u && u.getTenant() != null) {
                tenantId = u.getTenant().getId();
            } else if (auth != null && auth.getName() != null) {
                Usuario u = usuarioRepository.findByEmail(auth.getName()).orElse(null);
                if (u != null && u.getTenant() != null) {
                    tenantId = u.getTenant().getId();
                }
            }
        }
        if (tenantId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No se pudo resolver el Tenant ID.");
        }
        return tenantId;
    }

    private record ProductoVarianteRef(UUID productoId, UUID varianteId, BigDecimal precio, BigDecimal costo) {}
    private record DetalleDemo(UUID pedidoId, UUID productoId, UUID varianteId, int cantidad, BigDecimal precioUnitario, BigDecimal subtotal, BigDecimal costoSnapshot) {}
    private record PedidoDemo(UUID id, UUID tenantId, UUID clienteId, Integer sucursalId, UUID vendedorId, String numeroPedido, BigDecimal total, String estado, LocalDateTime fecha, String metodoPago, String canal, List<DetalleDemo> detalles) {}
}

