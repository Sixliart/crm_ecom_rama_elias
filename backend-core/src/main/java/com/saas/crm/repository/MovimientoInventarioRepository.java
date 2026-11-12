package com.saas.crm.repository;

import com.saas.crm.domain.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repositorio JPA para el historial de movimientos de inventario (Kardex).
 *
 * <p>Extiende {@link JpaSpecificationExecutor} para permitir filtros dinámicos
 * mediante {@code Specification<MovimientoInventario>}, evitando los problemas
 * de Hibernate 6 + PostgreSQL con parámetros UUID/Integer nulos en JPQL
 * ({@code :param IS NULL OR field = :param}).</p>
 */
@Repository
public interface MovimientoInventarioRepository
        extends JpaRepository<MovimientoInventario, UUID>,
                JpaSpecificationExecutor<MovimientoInventario> {
}

