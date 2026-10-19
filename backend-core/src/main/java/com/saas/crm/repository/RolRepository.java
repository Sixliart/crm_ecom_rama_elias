package com.saas.crm.repository;

import com.saas.crm.domain.entity.Rol;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio JPA para la entidad {@link Rol}.
 */
@Repository
public interface RolRepository extends JpaRepository<Rol, Integer> {

    /**
     * Busca un rol global (sin tenant) por su nombre.
     *
     * @param nombre nombre del rol, ej. "ROLE_ADMIN_EMPRESA"
     * @return rol envuelto en Optional
     */
    Optional<Rol> findByNombre(String nombre);

    /**
     * Busca todos los roles de un tenant específico.
     *
     * @param tenantId ID del tenant
     * @return lista de roles del tenant
     */
    List<Rol> findByTenantId(UUID tenantId);

    /**
     * Busca un rol por tenant y nombre.
     *
     * @param tenantId ID del tenant
     * @param nombre nombre del rol
     * @return rol envuelto en Optional
     */
    Optional<Rol> findByTenantIdAndNombre(UUID tenantId, String nombre);

    /**
     * Busca roles globales (tenant_id IS NULL).
     *
     * @return lista de roles globales
     */
    List<Rol> findByTenantIdIsNull();
}
