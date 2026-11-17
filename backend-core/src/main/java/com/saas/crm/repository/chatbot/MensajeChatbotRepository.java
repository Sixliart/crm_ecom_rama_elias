package com.saas.crm.repository.chatbot;

import com.saas.crm.domain.entity.chatbot.ConversacionChatbot;
import com.saas.crm.domain.entity.chatbot.MensajeChatbot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repositorio JPA para la entidad {@link MensajeChatbot}.
 */
@Repository
public interface MensajeChatbotRepository extends JpaRepository<MensajeChatbot, Long> {

    /**
     * Lista los mensajes de una conversación ordenados por fecha descendente.
     *
     * @param conversacion conversación propietaria
     * @return lista de mensajes ordenados
     */
    List<MensajeChatbot> findByConversacionOrderByCreatedAtDesc(ConversacionChatbot conversacion);

    /**
     * Lista los últimos N mensajes de una conversación.
     *
     * @param conversacion conversación propietaria
     * @param limit cantidad máxima de mensajes
     * @return lista de mensajes limitada
     */
    @Query(value = "SELECT * FROM mensaje_chatbot WHERE conversacion_id = :conversacionId ORDER BY created_at DESC LIMIT :limit", nativeQuery = true)
    List<MensajeChatbot> findTopNByConversacionOrderByCreatedAtDesc(@Param("conversacionId") UUID conversacionId, @Param("limit") int limit);
}
