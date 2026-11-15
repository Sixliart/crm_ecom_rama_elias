package com.saas.crm.domain.entity.chatbot;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Entidad JPA que mapea la tabla {@code mensaje_chatbot}.
 * Almacena los mensajes individuales de cada conversación.
 */
@Entity
@Table(name = "mensaje_chatbot")
@Getter
@Setter
@NoArgsConstructor
public class MensajeChatbot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversacion_id", nullable = false)
    private ConversacionChatbot conversacion;

    @Column(name = "rol", nullable = false, length = 20)
    private String rol; // 'user' o 'assistant'

    @Column(name = "contenido", columnDefinition = "TEXT", nullable = false)
    private String contenido;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
