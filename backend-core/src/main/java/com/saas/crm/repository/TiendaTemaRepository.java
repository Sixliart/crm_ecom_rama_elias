package com.saas.crm.repository;

import com.saas.crm.domain.entity.TiendaTema;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface TiendaTemaRepository extends JpaRepository<TiendaTema, UUID> {
    Optional<TiendaTema> findByTenantId(UUID tenantId);
}

