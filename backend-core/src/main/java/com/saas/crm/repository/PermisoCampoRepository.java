package com.saas.crm.repository;

import com.saas.crm.domain.entity.PermisoCampo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PermisoCampoRepository extends JpaRepository<PermisoCampo, Long> {

    List<PermisoCampo> findByTenantIdAndRolId(UUID tenantId, Integer rolId);

    List<PermisoCampo> findByTenantIdAndRolIdIn(UUID tenantId, Collection<Integer> rolIds);

    List<PermisoCampo> findByTenantId(UUID tenantId);

    Optional<PermisoCampo> findByTenantIdAndRolIdAndCampoProtegidoClave(UUID tenantId, Integer rolId, String claveCampo);

    void deleteByTenantIdAndRolIdAndCampoProtegidoClave(UUID tenantId, Integer rolId, String claveCampo);

    void deleteByTenantId(UUID tenantId);
}

