package com.saas.crm.repository;

import com.saas.crm.domain.entity.BitacoraAuditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repositorio Spring Data JPA para la entidad {@link BitacoraAuditoria}.
 */
@Repository
public interface BitacoraAuditoriaRepository extends JpaRepository<BitacoraAuditoria, Long> {

    /**
     * Consulta paginada de eventos de auditoría para un tenant, ordenados cronológicamente descendente.
     * Carga ansiosa de la relación usuario para evitar problemas N+1.
     *
     * @param tenantId UUID del tenant
     * @param pageable configuración de paginación
     * @return página de entidades {@link BitacoraAuditoria}
     */
    @EntityGraph(attributePaths = {"usuario"})
    Page<BitacoraAuditoria> findByTenantIdOrderByFechaHoraDesc(UUID tenantId, Pageable pageable);

    /**
     * Consulta paginada global de eventos de auditoría ordenados cronológicamente descendente.
     *
     * @param pageable configuración de paginación
     * @return página de entidades {@link BitacoraAuditoria}
     */
    @EntityGraph(attributePaths = {"usuario"})
    Page<BitacoraAuditoria> findAllByOrderByFechaHoraDesc(Pageable pageable);
}
