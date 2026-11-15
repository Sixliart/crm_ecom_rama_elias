package com.saas.crm.repository;

import com.saas.crm.domain.entity.Envio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EnvioRepository extends JpaRepository<Envio, UUID> {

    Optional<Envio> findByPedidoId(UUID pedidoId);

    Optional<Envio> findByTenantIdAndPedidoId(UUID tenantId, UUID pedidoId);

    List<Envio> findByTenantId(UUID tenantId);
}
