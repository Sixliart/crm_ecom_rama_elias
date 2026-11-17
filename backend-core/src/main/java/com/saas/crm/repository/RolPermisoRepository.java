package com.saas.crm.repository;

import com.saas.crm.domain.entity.RolPermiso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio JPA para la entidad {@link RolPermiso}.
 */
@Repository
public interface RolPermisoRepository extends JpaRepository<RolPermiso, Long> {

    /**
     * Busca todas las relaciones rol-permiso para un rol específico.
     *
     * @param rolId ID del rol
     * @return lista de relaciones rol-permiso
     */
    List<RolPermiso> findByRolId(Integer rolId);

    /**
     * Elimina todas las relaciones rol-permiso para un rol específico.
     *
     * @param rolId ID del rol
     */
    void deleteByRolId(Integer rolId);
}
