package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad para registrar y validar el código OTP de verificación de correo electrónico
 * ANTES de que el usuario proceda a elegir plan y pagar la suscripción del tenant.
 */
@Entity
@Table(name = "pre_onboarding_verificacion_email")
@Getter
@Setter
@NoArgsConstructor
public class PreOnboardingVerificacionEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @Column(name = "codigo", nullable = false, length = 10)
    private String codigo;

    @Column(name = "token", nullable = false, unique = true, length = 255)
    private String token;

    @Column(name = "subdominio", length = 100)
    private String subdominio;

    @Column(name = "nombre_completo", length = 200)
    private String nombreCompleto;

    @Column(name = "verificado", nullable = false)
    private Boolean verificado = false;

    @Column(name = "fecha_expiracion", nullable = false)
    private LocalDateTime fechaExpiracion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.verificado == null) {
            this.verificado = false;
        }
    }

    public boolean estaExpirado() {
        return LocalDateTime.now().isAfter(this.fechaExpiracion);
    }
}
