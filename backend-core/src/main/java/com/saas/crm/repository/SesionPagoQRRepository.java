package com.saas.crm.repository;

import com.saas.crm.domain.entity.SesionPagoQR;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio Spring Data JPA para la entidad {@link SesionPagoQR}.
 */
@Repository
public interface SesionPagoQRRepository extends JpaRepository<SesionPagoQR, UUID> {

    Optional<SesionPagoQR> findByIdAndEstado(UUID id, String estado);
}
