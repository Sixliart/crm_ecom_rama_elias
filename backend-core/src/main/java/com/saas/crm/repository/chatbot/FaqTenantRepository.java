package com.saas.crm.repository.chatbot;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.chatbot.FaqTenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repositorio JPA para la entidad {@link FaqTenant}.
 */
@Repository
public interface FaqTenantRepository extends JpaRepository<FaqTenant, UUID> {

    /**
     * Lista las FAQs activas de un tenant ordenadas por orden.
     *
     * @param tenant tenant propietario
     * @return lista de FAQs activas ordenadas
     */
    List<FaqTenant> findByTenantAndActivoTrueOrderByOrdenAsc(Tenant tenant);
}
