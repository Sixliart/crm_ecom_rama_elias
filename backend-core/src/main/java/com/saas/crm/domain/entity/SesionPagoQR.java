package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que representa una sesión de pago con código QR en el Onboarding público.
 * Gestiona el ciclo de vida asíncrono con expiración de 10 minutos para aprobación remota.
 */
@Entity
@Table(name = "sesion_pago_qr")
@Getter
@Setter
@NoArgsConstructor
public class SesionPagoQR {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "subdominio", nullable = false, length = 80)
    private String subdominio;

    @Column(name = "nombre_comercial", nullable = false, length = 150)
    private String nombreComercial;

    @Column(name = "plan_saas_id", nullable = false)
    private Integer planSaaSId;

    @Column(name = "admin_nombre_completo", nullable = false, length = 150)
    private String adminNombreCompleto;

    @Column(name = "admin_email", nullable = false, length = 150)
    private String adminEmail;

    @Column(name = "admin_password_hash", nullable = false, length = 255)
    private String adminPasswordHash;

    @Column(name = "monto", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "estado", nullable = false, length = 30)
    private String estado;

    @Column(name = "fecha_expiracion", nullable = false)
    private LocalDateTime fechaExpiracion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "tenant_creado_id")
    private UUID tenantCreadoId;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
