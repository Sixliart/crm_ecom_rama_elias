package com.saas.crm.domain.entity;

import com.saas.crm.domain.enums.NivelPermisoCampo;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Asignación explícita de nivel de acceso a un campo protegido para un rol dentro de un tenant.
 */
@Entity
@Table(
        name = "permiso_campo",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_permiso_campo_tenant_rol_campo",
                columnNames = {"tenant_id", "rol_id", "clave_campo"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class PermisoCampo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rol_id", nullable = false)
    private Rol rol;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "clave_campo", referencedColumnName = "clave", nullable = false)
    private CampoProtegido campoProtegido;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel", nullable = false, length = 20)
    private NivelPermisoCampo nivel = NivelPermisoCampo.OCULTO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public PermisoCampo(Tenant tenant, Rol rol, CampoProtegido campoProtegido, NivelPermisoCampo nivel) {
        this.tenant = tenant;
        this.rol = rol;
        this.campoProtegido = campoProtegido;
        this.nivel = nivel;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
}

