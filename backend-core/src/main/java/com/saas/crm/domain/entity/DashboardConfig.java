package com.saas.crm.domain.entity;

import com.saas.crm.domain.enums.Widget;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que almacena la personalización, orden y visibilidad
 * de widgets en el Dashboard dinámico por usuario y tenant.
 */
@Entity
@Table(
    name = "dashboard_config",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_dashboard_config_tenant_user_widget",
        columnNames = {"tenant_id", "usuario_id", "widget"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class DashboardConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "widget", nullable = false, length = 60)
    private Widget widget;

    @Column(name = "orden", nullable = false)
    private Integer orden = 0;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Column(name = "configuracion_json", columnDefinition = "TEXT")
    private String configuracionJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.orden == null) {
            this.orden = 0;
        }
        if (this.activo == null) {
            this.activo = true;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

