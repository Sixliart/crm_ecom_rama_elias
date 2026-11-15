package com.saas.crm.repository;

import com.saas.crm.domain.entity.Carrito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CarritoRepository extends JpaRepository<Carrito, UUID> {

    Optional<Carrito> findByTenantIdAndSessionToken(UUID tenantId, String sessionToken);

    Optional<Carrito> findByTenantIdAndUsuarioClienteId(UUID tenantId, UUID usuarioClienteId);

    @Query("SELECT c FROM Carrito c WHERE c.tenant.subdominio = :subdominio AND c.sessionToken = :sessionToken")
    Optional<Carrito> findByTenantSubdominioAndSessionToken(
            @Param("subdominio") String subdominio,
            @Param("sessionToken") String sessionToken
    );
}
