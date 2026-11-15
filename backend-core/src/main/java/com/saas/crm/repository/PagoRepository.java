package com.saas.crm.repository;

import com.saas.crm.domain.entity.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PagoRepository extends JpaRepository<Pago, UUID> {

    List<Pago> findByPedidoId(UUID pedidoId);

    Optional<Pago> findFirstByPedidoIdOrderByCreatedAtDesc(UUID pedidoId);

    Optional<Pago> findByTenantIdAndPedidoId(UUID tenantId, UUID pedidoId);
}
