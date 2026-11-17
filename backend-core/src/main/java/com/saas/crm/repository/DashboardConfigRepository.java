package com.saas.crm.repository;

import com.saas.crm.domain.entity.DashboardConfig;
import com.saas.crm.domain.enums.Widget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DashboardConfigRepository extends JpaRepository<DashboardConfig, UUID> {

    List<DashboardConfig> findByTenantIdAndUsuarioIdOrderByOrdenAsc(UUID tenantId, UUID usuarioId);

    Optional<DashboardConfig> findByTenantIdAndUsuarioIdAndWidget(UUID tenantId, UUID usuarioId, Widget widget);

    @Modifying
    @Query("DELETE FROM DashboardConfig d WHERE d.tenant.id = :tenantId AND d.usuario.id = :usuarioId")
    void deleteByTenantIdAndUsuarioId(@Param("tenantId") UUID tenantId, @Param("usuarioId") UUID usuarioId);
}

