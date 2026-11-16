package com.saas.crm.repository;

import com.saas.crm.domain.entity.PedidoHistorialEstado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PedidoHistorialEstadoRepository extends JpaRepository<PedidoHistorialEstado, Long> {

    List<PedidoHistorialEstado> findByPedidoIdOrderByFechaAsc(UUID pedidoId);

    List<PedidoHistorialEstado> findByTenantIdAndPedidoIdOrderByFechaAsc(UUID tenantId, UUID pedidoId);
}

