package com.saas.crm.domain.entity.chatbot;

import com.saas.crm.domain.entity.Tenant;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que mapea la tabla {@code configuracion_chatbot}.
 * Almacena la configuración del chatbot específica para cada tenant.
 */
@Entity
@Table(name = "configuracion_chatbot")
@Getter
@Setter
@NoArgsConstructor
public class ConfiguracionChatbot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false, unique = true)
    private Tenant tenant;

    @Column(name = "mensaje_bienvenida", columnDefinition = "TEXT")
    private String mensajeBienvenida;

    @Column(name = "politica_envios", columnDefinition = "TEXT")
    private String politicaEnvios;

    @Column(name = "politica_devoluciones", columnDefinition = "TEXT")
    private String politicaDevoluciones;

    @Column(name = "politica_pagos", columnDefinition = "TEXT")
    private String politicaPagos;

    @Column(name = "horario_atencion", columnDefinition = "TEXT")
    private String horarioAtencion;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
