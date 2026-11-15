package com.saas.crm.repository.chatbot;

import com.saas.crm.domain.entity.chatbot.ConfiguracionChatbot;
import com.saas.crm.domain.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio JPA para la entidad {@link ConfiguracionChatbot}.
 */
@Repository
public interface ConfiguracionChatbotRepository extends JpaRepository<ConfiguracionChatbot, UUID> {

    /**
     * Busca la configuración del chatbot por tenant.
     *
     * @param tenant tenant propietario
     * @return configuración envuelta en Optional
     */
    Optional<ConfiguracionChatbot> findByTenant(Tenant tenant);
}
