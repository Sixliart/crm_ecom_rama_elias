package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que mapea la tabla {@code tenant} (empresa inquilina).
 * Contiene la relación hacia {@link PlanSaaS} a través de la columna {@code plan_saas_id}.
 */
@Entity
@Table(name = "tenant")
@Getter
@Setter
@NoArgsConstructor
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_saas_id", nullable = false)
    private PlanSaaS planSaaS;

    @Column(name = "nombre_comercial", nullable = false, length = 150)
    private String nombreComercial;

    @Column(name = "subdominio", nullable = false, unique = true, length = 80)
    private String subdominio;

    @Column(name = "estado_suscripcion", nullable = false, length = 50)
    private String estadoSuscripcion;

    @Column(name = "fecha_vencimiento_plan")
    private LocalDateTime fechaVencimientoPlan;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @Column(name = "logo_url", columnDefinition = "TEXT")
    private String logoUrl;

    @Column(name = "color_primario", length = 20)
    private String colorPrimario = "#2563eb";

    @Column(name = "color_secundario", length = 20)
    private String colorSecundario = "#0f172a";

    @Column(name = "moneda", length = 10)
    private String moneda = "BOB";

    @Column(name = "zona_horaria", length = 50)
    private String zonaHoraria = "America/La_Paz";

    @Column(name = "idioma", length = 10)
    private String idioma = "es";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Inicializa {@code createdAt} automáticamente antes de la primera persistencia. */
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
