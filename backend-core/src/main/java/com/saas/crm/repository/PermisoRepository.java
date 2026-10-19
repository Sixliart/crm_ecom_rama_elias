package com.saas.crm.repository;

import com.saas.crm.domain.entity.Permiso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio JPA para la entidad {@link Permiso}.
 */
@Repository
public interface PermisoRepository extends JpaRepository<Permiso, Integer> {

    /**
     * Busca un permiso por su código único.
     *
     * @param codigo código del permiso, ej. "view_dashboard"
     * @return permiso envuelto en Optional
     */
    Optional<Permiso> findByCodigo(String codigo);
}
