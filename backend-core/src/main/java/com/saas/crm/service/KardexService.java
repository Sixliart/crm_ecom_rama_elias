package com.saas.crm.service;

import com.saas.crm.domain.entity.*;
import com.saas.crm.dto.inventario.MovimientoInventarioResponse;
import com.saas.crm.dto.inventario.TransferenciaItemRequest;
import com.saas.crm.dto.inventario.TransferenciaLoteRequest;
import com.saas.crm.dto.inventario.TransferenciaStockRequest;
import com.saas.crm.dto.inventario.TransferenciaStockResponse;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.repository.*;
import com.saas.crm.security.audit.Auditable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Servicio transaccional para la gestión del Kardex (historial de movimientos de inventario)
 * y traspasos atómicos entre sucursales.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KardexService {

    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final SucursalRepository sucursalRepository;
    private final VarianteProductoRepository varianteProductoRepository;
    private final TenantRepository tenantRepository;

    /**
     * Registra un movimiento individual de inventario en el Kardex dentro de la transacción activa.
     *
     * @param tenant              Tenant propietario
     * @param sucursal            Sucursal donde ocurre el movimiento
     * @param variante            Variante de producto afectada
     * @param usuario             Usuario que ejecutó la acción (opcional, se resuelve por contexto si es null)
     * @param tipoMovimiento      Tipo de movimiento ('ENTRADA_MANUAL', 'SALIDA_MANUAL', 'VENTA', etc.)
     * @param cantidad            Cantidad física afectada (se guarda como valor positivo)
     * @param stockAnterior       Stock físico previo a la operación
     * @param stockNuevo          Stock físico posterior a la operación
     * @param referenciaDocumento Referencia de pedido, traspaso o ajuste
     * @param motivo              Descripción o justificación
     * @return {@link MovimientoInventario} persistido
     */
    @Transactional
    public MovimientoInventario registrarMovimiento(
            Tenant tenant,
            Sucursal sucursal,
            VarianteProducto variante,
            Usuario usuario,
            String tipoMovimiento,
            int cantidad,
            int stockAnterior,
            int stockNuevo,
            String referenciaDocumento,
            String motivo
    ) {
        if (cantidad <= 0) {
            log.warn("Intento de registrar movimiento con cantidad no positiva: {}", cantidad);
            cantidad = Math.abs(cantidad);
        }

        Usuario usuarioFinal = usuario != null ? usuario : obtenerUsuarioEnSesion();

        MovimientoInventario movimiento = MovimientoInventario.builder()
                .tenant(tenant)
                .sucursal(sucursal)
                .varianteProducto(variante)
                .usuario(usuarioFinal)
                .tipoMovimiento(tipoMovimiento)
                .cantidad(cantidad)
                .stockAnterior(stockAnterior)
                .stockNuevo(stockNuevo)
                .referenciaDocumento(referenciaDocumento)
                .motivo(motivo)
                .createdAt(LocalDateTime.now())
                .build();

        MovimientoInventario guardado = movimientoInventarioRepository.save(movimiento);
        log.info("[Kardex] Movimiento registrado: [tipo={}] [sucursal={}] [variante={}] [cant={}] [ant={} -> nvo={}] [ref={}]",
                tipoMovimiento,
                sucursal != null ? sucursal.getNombre() : "N/A",
                variante != null ? variante.getSku() : "N/A",
                cantidad,
                stockAnterior,
                stockNuevo,
                referenciaDocumento);

        return guardado;
    }

    /**
     * Ejecuta una transferencia atómica de stock entre dos sucursales del mismo tenant.
     * Soporta transferencias de un solo ítem o múltiples ítems por lote.
     * Aplica bloqueo pesimista ordenado de menor a mayor ID de sucursal y variante para prevenir deadlocks en PostgreSQL.
     *
     * @param tenantId    UUID del tenant
     * @param usuarioAuth Usuario autenticado que solicita el traspaso
     * @param request     Payload con sucursales, variante(s), cantidad y motivo
     * @return {@link TransferenciaStockResponse} con los datos del traspaso y movimientos generados
     */
    @Auditable(modulo = "INVENTARIO", accion = "TRANSFERENCIA_STOCK", descripcion = "Transferencia de stock entre sucursales")
    @Transactional
    public TransferenciaStockResponse transferirStock(
            UUID tenantId,
            Usuario usuarioAuth,
            TransferenciaStockRequest request
    ) {
        List<TransferenciaItemRequest> items = request.obtenerItemsNormalizados();
        if (items.isEmpty()) {
            throw new BadRequestException("Debe especificar al menos un ítem o variante a transferir con cantidad mayor a 0.");
        }
        return ejecutarTransferenciaLote(
                tenantId,
                usuarioAuth,
                request.sucursalOrigenId(),
                request.sucursalDestinoId(),
                request.motivo(),
                items
        );
    }

    /**
     * Sobrecarga para procesar directamente solicitudes en lote ({@link TransferenciaLoteRequest}).
     */
    @Auditable(modulo = "INVENTARIO", accion = "TRANSFERENCIA_STOCK", descripcion = "Transferencia de stock entre sucursales")
    @Transactional
    public TransferenciaStockResponse transferirStock(
            UUID tenantId,
            Usuario usuarioAuth,
            TransferenciaLoteRequest request
    ) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new BadRequestException("La lista de ítems a transferir no puede estar vacía.");
        }
        return ejecutarTransferenciaLote(
                tenantId,
                usuarioAuth,
                request.sucursalOrigenId(),
                request.sucursalDestinoId(),
                request.motivo(),
                request.items()
        );
    }

    /**
     * Lógica central transaccional para traspasos de uno o múltiples ítems entre sucursales.
     * Agrupa ítems duplicados, valida disponibilidad, adquiere bloqueos ordenados y persiste asientos bajo un único código TRASP.
     */
    private TransferenciaStockResponse ejecutarTransferenciaLote(
            UUID tenantId,
            Usuario usuarioAuth,
            Integer sucursalOrigenId,
            Integer sucursalDestinoId,
            String motivo,
            List<TransferenciaItemRequest> items
    ) {
        log.info("Iniciando transferencia de stock: tenant={} de sucursal {} a {} (totalItems={})",
                tenantId, sucursalOrigenId, sucursalDestinoId, items.size());

        // 1. Validar que origen != destino
        if (sucursalOrigenId.equals(sucursalDestinoId)) {
            throw new BadRequestException("La sucursal de origen y destino deben ser diferentes.");
        }

        // 2. Validar sucursales de origen y destino
        Sucursal sucursalOrigen = sucursalRepository.findByIdAndTenantId(sucursalOrigenId, tenantId)
                .orElseThrow(() -> new BadRequestException("La sucursal de origen no existe o no pertenece al tenant."));

        if (!Boolean.TRUE.equals(sucursalOrigen.getActivo())) {
            throw new BadRequestException("La sucursal de origen se encuentra inactiva.");
        }

        Sucursal sucursalDestino = sucursalRepository.findByIdAndTenantId(sucursalDestinoId, tenantId)
                .orElseThrow(() -> new BadRequestException("La sucursal de destino no existe o no pertenece al tenant."));

        if (!Boolean.TRUE.equals(sucursalDestino.getActivo())) {
            throw new BadRequestException("La sucursal de destino se encuentra inactiva.");
        }

        // 3. Resolver Tenant
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("Tenant no encontrado."));

        // 4. Validar y agrupar cantidades por variante para evitar duplicados en el lote
        Map<UUID, Integer> cantidadesPorVariante = new LinkedHashMap<>();
        for (TransferenciaItemRequest item : items) {
            if (item == null || item.varianteProductoId() == null) {
                throw new BadRequestException("Cada ítem debe tener una variante de producto obligatoria.");
            }
            if (item.cantidad() == null || item.cantidad() < 1) {
                throw new BadRequestException("La cantidad a transferir debe ser al menos 1.");
            }
            cantidadesPorVariante.merge(item.varianteProductoId(), item.cantidad(), Integer::sum);
        }

        // 5. Validar existencia y estado activo de todas las variantes
        Map<UUID, VarianteProducto> variantesMap = new HashMap<>();
        for (UUID varianteId : cantidadesPorVariante.keySet()) {
            VarianteProducto variante = varianteProductoRepository.findByIdAndTenantId(varianteId, tenantId)
                    .orElseThrow(() -> new BadRequestException("La variante de producto no existe o no pertenece al tenant: " + varianteId));

            if (!Boolean.TRUE.equals(variante.getActivo())) {
                throw new BadRequestException("La variante de producto seleccionada se encuentra inactiva: " + variante.getNombreVariante());
            }
            variantesMap.put(varianteId, variante);
        }

        // 6. Adquisición pesimista ordenada de locks (SELECT ... FOR UPDATE) para prevenir deadlocks
        // Se ordena primero por variante (UUID) y luego por menor a mayor sucursal ID
        int idMenor = Math.min(sucursalOrigenId, sucursalDestinoId);
        int idMayor = Math.max(sucursalOrigenId, sucursalDestinoId);

        List<UUID> variantesOrdenadas = new ArrayList<>(cantidadesPorVariante.keySet());
        variantesOrdenadas.sort(Comparator.comparing(UUID::toString));

        Map<UUID, StockSucursal> stocksOrigenMap = new HashMap<>();
        Map<UUID, StockSucursal> stocksDestinoMap = new HashMap<>();

        for (UUID vId : variantesOrdenadas) {
            Optional<StockSucursal> optMenor = stockSucursalRepository.findBySucursalAndVarianteForUpdate(idMenor, vId, tenantId);
            Optional<StockSucursal> optMayor = stockSucursalRepository.findBySucursalAndVarianteForUpdate(idMayor, vId, tenantId);

            StockSucursal stockOrigen = (sucursalOrigenId == idMenor) ? optMenor.orElse(null) : optMayor.orElse(null);
            StockSucursal stockDestino = (sucursalDestinoId == idMenor) ? optMenor.orElse(null) : optMayor.orElse(null);

            stocksOrigenMap.put(vId, stockOrigen);
            stocksDestinoMap.put(vId, stockDestino);
        }

        // 7. Validar disponibilidad de stock en origen para todas las variantes
        for (Map.Entry<UUID, Integer> entry : cantidadesPorVariante.entrySet()) {
            UUID vId = entry.getKey();
            int cantidadSolicitada = entry.getValue();
            StockSucursal stockOrigen = stocksOrigenMap.get(vId);
            VarianteProducto variante = variantesMap.get(vId);

            int disponible = (stockOrigen != null) ? stockOrigen.getStockDisponible() : 0;
            if (stockOrigen == null || disponible < cantidadSolicitada) {
                throw new BadRequestException(
                        String.format("Stock insuficiente en origen (%s) para '%s'. Disponible: %d, Solicitado: %d",
                                sucursalOrigen.getNombre(),
                                variante.getNombreVariante(),
                                disponible,
                                cantidadSolicitada)
                );
            }
        }

        // 8. Ejecutar traslados de stock y registrar asientos en Kardex bajo un código único
        String refDocumento = "TRASP-" + System.currentTimeMillis();
        List<MovimientoInventarioResponse> movimientosSalida = new ArrayList<>();
        List<MovimientoInventarioResponse> movimientosEntrada = new ArrayList<>();
        List<MovimientoInventarioResponse> todosMovimientos = new ArrayList<>();

        for (Map.Entry<UUID, Integer> entry : cantidadesPorVariante.entrySet()) {
            UUID vId = entry.getKey();
            int cantidad = entry.getValue();
            VarianteProducto variante = variantesMap.get(vId);
            StockSucursal stockOrigen = stocksOrigenMap.get(vId);
            StockSucursal stockDestino = stocksDestinoMap.get(vId);

            // 8a. Descontar en origen
            int stockOrigenAnterior = stockOrigen.getStockFisico();
            int stockOrigenNuevo = stockOrigenAnterior - cantidad;
            stockOrigen.setStockFisico(stockOrigenNuevo);
            stockSucursalRepository.save(stockOrigen);

            // 8b. Incrementar o inicializar en destino
            if (stockDestino == null) {
                stockDestino = new StockSucursal();
                stockDestino.setTenant(tenant);
                stockDestino.setSucursal(sucursalDestino);
                stockDestino.setVarianteProducto(variante);
                stockDestino.setStockFisico(0);
                stockDestino.setStockReservado(0);
                stockDestino.setStockMinimo(5);
            }
            int stockDestinoAnterior = stockDestino.getStockFisico();
            int stockDestinoNuevo = stockDestinoAnterior + cantidad;
            stockDestino.setStockFisico(stockDestinoNuevo);
            stockSucursalRepository.save(stockDestino);

            // 8c. Movimientos de Kardex
            String motivoSalida = (motivo != null && !motivo.isBlank())
                    ? motivo + " (Traspaso hacia " + sucursalDestino.getNombre() + ")"
                    : "Traspaso de salida hacia " + sucursalDestino.getNombre();
            String motivoEntrada = (motivo != null && !motivo.isBlank())
                    ? motivo + " (Traspaso desde " + sucursalOrigen.getNombre() + ")"
                    : "Traspaso de entrada desde " + sucursalOrigen.getNombre();

            MovimientoInventario movSalida = registrarMovimiento(
                    tenant,
                    sucursalOrigen,
                    variante,
                    usuarioAuth,
                    "TRANSFERENCIA_SALIDA",
                    cantidad,
                    stockOrigenAnterior,
                    stockOrigenNuevo,
                    refDocumento,
                    motivoSalida
            );

            MovimientoInventario movEntrada = registrarMovimiento(
                    tenant,
                    sucursalDestino,
                    variante,
                    usuarioAuth,
                    "TRANSFERENCIA_ENTRADA",
                    cantidad,
                    stockDestinoAnterior,
                    stockDestinoNuevo,
                    refDocumento,
                    motivoEntrada
            );

            MovimientoInventarioResponse resSalida = toResponse(movSalida);
            MovimientoInventarioResponse resEntrada = toResponse(movEntrada);

            movimientosSalida.add(resSalida);
            movimientosEntrada.add(resEntrada);
            todosMovimientos.add(resSalida);
            todosMovimientos.add(resEntrada);

            log.info("Transferencia {} ítem '{}' ({} un.): {} -> {}",
                    refDocumento, variante.getNombreVariante(), cantidad,
                    sucursalOrigen.getNombre(), sucursalDestino.getNombre());
        }

        return new TransferenciaStockResponse(
                refDocumento,
                "Traspaso completado exitosamente",
                movimientosSalida.isEmpty() ? null : movimientosSalida.get(0),
                movimientosEntrada.isEmpty() ? null : movimientosEntrada.get(0),
                todosMovimientos
        );
    }

    /**
     * Consulta paginada y filtrable de movimientos de Kardex para un tenant.
     *
     * <p>Usa {@link Specification} para construir filtros dinámicos en lugar de JPQL con
     * {@code (:param IS NULL OR field = :param)}, evitando errores de Hibernate 6 + PostgreSQL
     * con parámetros UUID/Integer nulos.</p>
     */
    @Transactional(readOnly = true)
    public Page<MovimientoInventarioResponse> listarMovimientos(
            UUID tenantId,
            Integer sucursalId,
            UUID varianteProductoId,
            String tipoMovimiento,
            Pageable pageable
    ) {
        String tipoNorm = (tipoMovimiento != null && !tipoMovimiento.isBlank() && !"TODOS".equalsIgnoreCase(tipoMovimiento))
                ? tipoMovimiento.trim().toUpperCase()
                : null;

        // Construir filtros dinámicos con Specification para evitar problemas Hibernate 6 + PG con nulos
        Specification<MovimientoInventario> spec = Specification.where(
                (root, q, cb) -> cb.equal(root.get("tenant").get("id"), tenantId)
        );

        if (sucursalId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("sucursal").get("id"), sucursalId));
        }
        if (varianteProductoId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("varianteProducto").get("id"), varianteProductoId));
        }
        if (tipoNorm != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("tipoMovimiento"), tipoNorm));
        }

        return movimientoInventarioRepository.findAll(spec, pageable)
                .map(this::toResponse);
    }

    /**
     * Mapea una entidad JPA a su DTO inmutable.
     */
    public MovimientoInventarioResponse toResponse(MovimientoInventario m) {
        String sucursalNombre = m.getSucursal() != null ? m.getSucursal().getNombre() : null;
        Integer sucursalId = m.getSucursal() != null ? m.getSucursal().getId() : null;

        String productoNombre = null;
        String varianteNombre = null;
        String sku = null;

        if (m.getVarianteProducto() != null) {
            varianteNombre = m.getVarianteProducto().getNombreVariante();
            sku = m.getVarianteProducto().getSku();
            if (m.getVarianteProducto().getProducto() != null) {
                productoNombre = m.getVarianteProducto().getProducto().getNombre();
            }
        }

        String usuarioNombre = m.getUsuario() != null ? m.getUsuario().getNombreCompleto() : "Sistema";

        return new MovimientoInventarioResponse(
                m.getId(),
                sucursalId,
                sucursalNombre,
                productoNombre,
                varianteNombre,
                sku,
                m.getTipoMovimiento(),
                m.getCantidad(),
                m.getStockAnterior(),
                m.getStockNuevo(),
                m.getReferenciaDocumento(),
                m.getMotivo(),
                usuarioNombre,
                m.getCreatedAt()
        );
    }

    private Usuario obtenerUsuarioEnSesion() {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof Usuario u) {
                return u;
            }
        } catch (Exception ignored) {
            // Contexto anónimo o de prueba sin usuario en SecurityContext
        }
        return null;
    }
}

