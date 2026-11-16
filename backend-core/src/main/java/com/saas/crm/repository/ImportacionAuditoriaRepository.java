package com.saas.crm.repository;

import com.saas.crm.domain.entity.ImportacionAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ImportacionAuditoriaRepository extends JpaRepository<ImportacionAuditoria, UUID> {
    List<ImportacionAuditoria> findByTenantIdOrderByFechaHoraDesc(UUID tenantId);
}

