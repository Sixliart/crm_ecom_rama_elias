package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad que representa la personalización visual y tema de la tienda pública de un tenant.
 */
@Entity
@Table(name = "tienda_tema")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TiendaTema {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false, unique = true)
    private Tenant tenant;

    @Column(name = "color_primario", nullable = false, length = 20)
    @Builder.Default
    private String colorPrimario = "#2563eb";

    @Column(name = "color_secundario", nullable = false, length = 20)
    @Builder.Default
    private String colorSecundario = "#0f172a";

    @Column(name = "color_acento", nullable = false, length = 20)
    @Builder.Default
    private String colorAcento = "#38bdf8";

    @Column(name = "color_fondo", nullable = false, length = 20)
    @Builder.Default
    private String colorFondo = "#f8fafc";

    @Column(name = "color_texto", nullable = false, length = 20)
    @Builder.Default
    private String colorTexto = "#0f172a";

    @Column(name = "hero_color_inicio", nullable = false, length = 20)
    @Builder.Default
    private String heroColorInicio = "#312e81";

    @Column(name = "hero_color_fin", nullable = false, length = 20)
    @Builder.Default
    private String heroColorFin = "#020617";

    @Column(name = "hero_imagen_url", columnDefinition = "TEXT")
    private String heroImagenUrl;

    @Column(name = "fuente_titulos", nullable = false, length = 100)
    @Builder.Default
    private String fuenteTitulos = "Inter";

    @Column(name = "fuente_texto", nullable = false, length = 100)
    @Builder.Default
    private String fuenteTexto = "Inter";

    @Column(name = "logo_url", columnDefinition = "TEXT")
    private String logoUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

