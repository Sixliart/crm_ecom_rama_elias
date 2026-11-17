package com.saas.crm.repository;

import com.saas.crm.domain.entity.StockSucursal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio JPA para {@link StockSucursal}.
 *
 * <p>Las consultas de stock siempre están acotadas por {@code tenantId}
 * o por la combinación {@code sucursalId + varianteProductoId}.</p>
 */
@Repository
public interface StockSucursalRepository extends JpaRepository<StockSucursal, Long> {

    /**
     * Busca el registro de stock de una variante en una sucursal con bloqueo pesimista de escritura (SELECT ... FOR UPDATE).
     * Evita condiciones de carrera y sobreventas en operaciones concurrentes de inventario.
     *
     * @param sucursalId ID de la sucursal
     * @param varianteId UUID de la variante
     * @param tenantId   UUID del tenant
     * @return opcional con el registro de stock bloqueado
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StockSucursal s WHERE s.sucursal.id = :sucursalId AND s.varianteProducto.id = :varianteId AND s.tenant.id = :tenantId")
    Optional<StockSucursal> findBySucursalAndVarianteForUpdate(
            @Param("sucursalId") Integer sucursalId,
            @Param("varianteId") UUID varianteId,
            @Param("tenantId") UUID tenantId
    );

    /**
     * Busca el registro de stock de una variante en una sucursal concreta.
     * Usado para operaciones atómicas de reserva y consolidación.
     *
     * @param sucursalId         ID de la sucursal
     * @param varianteProductoId UUID de la variante
     * @return opcional con el registro de stock si existe
     */
    Optional<StockSucursal> findBySucursalIdAndVarianteProductoId(Integer sucursalId, UUID varianteProductoId);

    /**
     * Busca el registro de stock de una variante en una sucursal concreta,
     * validando además que pertenezca al tenant indicado.
     * Usado en la operación de ajuste de stock para garantizar aislamiento multi-tenant.
     *
     * @param sucursalId         ID de la sucursal
     * @param varianteProductoId UUID de la variante
     * @param tenantId           UUID del tenant
     * @return opcional con el registro de stock si existe
     */
    Optional<StockSucursal> findBySucursalIdAndVarianteProductoIdAndTenantId(
            Integer sucursalId, UUID varianteProductoId, UUID tenantId);

    /**
     * Lista todos los registros de stock de una sucursal dentro del tenant.
     *
     * @param sucursalId ID de la sucursal
     * @param tenantId   UUID del tenant
     * @return lista de stocks de la sucursal
     */
    List<StockSucursal> findBySucursalIdAndTenantId(Integer sucursalId, UUID tenantId);

    /**
     * Lista todos los registros de stock de una variante dentro del tenant.
     *
     * @param varianteProductoId UUID de la variante
     * @param tenantId           UUID del tenant
     * @return lista de stocks de la variante
     */
    List<StockSucursal> findByVarianteProductoIdAndTenantId(UUID varianteProductoId, UUID tenantId);
}
