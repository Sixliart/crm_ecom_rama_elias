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
}
