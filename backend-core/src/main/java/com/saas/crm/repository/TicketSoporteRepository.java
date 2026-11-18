package com.saas.crm.repository;

import com.saas.crm.domain.entity.TicketSoporte;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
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

    List<TicketSoporte> findByTenantIdAndClienteIdOrderByCreatedAtDesc(UUID tenantId, UUID clienteId);

    @Query("SELECT t FROM TicketSoporte t WHERE t.tenant.id = :tenantId AND t.cliente.usuarioAuth.id = :usuarioId ORDER BY t.createdAt DESC")
    List<TicketSoporte> findByTenantIdAndClienteUsuarioIdOrderByCreatedAtDesc(@Param("tenantId") UUID tenantId, @Param("usuarioId") UUID usuarioId);

    /**
     * Obtiene los tickets de soporte en estado ABIERTO ordenados por antigüedad para atención prioritaria.
     *
     * @param tenantId UUID del tenant
     * @param pageable limitador y paginador
     * @return lista de tickets abiertos prioritarios
     */
    @Query("SELECT t FROM TicketSoporte t WHERE t.tenant.id = :tenantId AND t.estado = 'ABIERTO' ORDER BY t.createdAt ASC")
    List<TicketSoporte> findTopTicketsAbiertos(@Param("tenantId") UUID tenantId, Pageable pageable);
}

