package com.saas.crm.repository;

import com.saas.crm.domain.entity.TicketSoporte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data JPA para la entidad {@link TicketSoporte}.
 * Extiende {@link JpaSpecificationExecutor} para permitir filtros dinámicos limpios
 * sin problemas de tipos nulos en Hibernate 6 y PostgreSQL.
 */
@Repository
public interface TicketSoporteRepository extends JpaRepository<TicketSoporte, UUID>, JpaSpecificationExecutor<TicketSoporte> {

    Optional<TicketSoporte> findByIdAndTenantId(UUID id, UUID tenantId);

    long countByTenantId(UUID tenantId);

    boolean existsByTenantIdAndNumeroTicket(UUID tenantId, String numeroTicket);

    long countByTenantIdAndEstado(UUID tenantId, String estado);
}

