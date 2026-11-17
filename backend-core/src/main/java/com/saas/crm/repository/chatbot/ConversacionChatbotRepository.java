package com.saas.crm.repository.chatbot;

import com.saas.crm.domain.entity.chatbot.ConversacionChatbot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repositorio JPA para la entidad {@link ConversacionChatbot}.
 */
@Repository
public interface ConversacionChatbotRepository extends JpaRepository<ConversacionChatbot, UUID> {

    /**
     * Busca una conversación por su conversation_id público.
     *
     * @param conversationId identificador público de la conversación
     * @return conversación envuelta en Optional
     */
    Optional<ConversacionChatbot> findByConversationId(UUID conversationId);
}
