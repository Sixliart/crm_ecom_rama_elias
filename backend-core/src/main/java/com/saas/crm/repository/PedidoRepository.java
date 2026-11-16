package com.saas.crm.repository;

import com.saas.crm.domain.entity.Pedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, UUID> {

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.cliente " +
           "LEFT JOIN FETCH p.sucursal " +
           "LEFT JOIN FETCH p.vendedor " +
           "WHERE p.tenant.id = :tenantId " +
           "ORDER BY p.createdAt DESC")
    List<Pedido> findByTenantIdOrderByCreatedAtDesc(@Param("tenantId") UUID tenantId);

    Page<Pedido> findByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.cliente " +
           "LEFT JOIN FETCH p.sucursal " +
           "LEFT JOIN FETCH p.vendedor " +
           "WHERE p.id = :id AND p.tenant.id = :tenantId")
    Optional<Pedido> findByIdAndTenantId(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    long countByTenantId(UUID tenantId);

    boolean existsByTenantIdAndNumeroPedido(UUID tenantId, String numeroPedido);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.detalles d " +
           "LEFT JOIN FETCH d.producto " +
           "LEFT JOIN FETCH d.variante " +
           "LEFT JOIN FETCH p.sucursal " +
           "LEFT JOIN FETCH p.sucursalOrigen " +
           "LEFT JOIN FETCH p.cliente " +
           "WHERE p.tenant.id = :tenantId AND LOWER(p.numeroPedido) = LOWER(:numeroPedido)")
    Optional<Pedido> findByTenantIdAndNumeroPedidoIgnoreCase(
            @Param("tenantId") UUID tenantId,
            @Param("numeroPedido") String numeroPedido);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.detalles d " +
           "LEFT JOIN FETCH p.sucursal s " +
           "WHERE p.estado = 'PENDIENTE_PAGO' " +
           "AND p.fechaExpiracionReserva IS NOT NULL " +
           "AND p.fechaExpiracionReserva < :ahora")
    List<Pedido> findPedidosExpirados(@Param("ahora") java.time.LocalDateTime ahora);

    List<Pedido> findByTenantIdAndSessionToken(UUID tenantId, String sessionToken);

    @Query("SELECT COUNT(p) FROM Pedido p WHERE p.tenant.id = :tenantId AND p.estado IN ('PENDIENTE', 'PENDIENTE_PAGO')")
    long countPendientesByTenantId(@Param("tenantId") UUID tenantId);

    long countByTenantIdAndEstadoIn(UUID tenantId, List<String> estados);

    @Query("SELECT p FROM Pedido p WHERE p.tenant.id = :tenantId AND p.cliente IS NULL")
    List<Pedido> findUnlinkedPedidosByTenantId(@Param("tenantId") UUID tenantId);

    long countByTenantIdAndClienteId(UUID tenantId, UUID clienteId);

    Page<Pedido> findByTenantIdAndClienteIdOrderByCreatedAtDesc(UUID tenantId, UUID clienteId, Pageable pageable);

    List<Pedido> findByTenantIdAndClienteIdOrderByCreatedAtDesc(UUID tenantId, UUID clienteId);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.cliente " +
           "LEFT JOIN FETCH p.sucursal " +
           "WHERE p.tenant.id = :tenantId AND (p.cliente.id = :clienteId OR (p.emailComprador IS NOT NULL AND LOWER(p.emailComprador) = LOWER(:email))) " +
           "ORDER BY p.createdAt DESC")
    List<Pedido> findByTenantIdAndClienteIdOrEmail(
            @Param("tenantId") UUID tenantId,
            @Param("clienteId") UUID clienteId,
            @Param("email") String email);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.detalles d " +
           "LEFT JOIN FETCH d.producto " +
           "LEFT JOIN FETCH d.variante " +
           "LEFT JOIN FETCH p.sucursal " +
           "WHERE p.id = :id AND p.tenant.id = :tenantId AND p.cliente.id = :clienteId")
    Optional<Pedido> findByIdAndTenantIdAndClienteIdWithRelations(
            @Param("id") UUID id,
            @Param("tenantId") UUID tenantId,
            @Param("clienteId") UUID clienteId);

    @Query("SELECT p FROM Pedido p " +
           "LEFT JOIN FETCH p.detalles d " +
           "LEFT JOIN FETCH d.producto " +
           "LEFT JOIN FETCH d.variante " +
           "LEFT JOIN FETCH p.sucursal " +
           "WHERE p.id = :id AND p.tenant.id = :tenantId AND (p.cliente.id = :clienteId OR (p.emailComprador IS NOT NULL AND LOWER(p.emailComprador) = LOWER(:email)))")
    Optional<Pedido> findByIdAndTenantIdAndClienteIdOrEmailWithRelations(
            @Param("id") UUID id,
            @Param("tenantId") UUID tenantId,
            @Param("clienteId") UUID clienteId,
            @Param("email") String email);
}
