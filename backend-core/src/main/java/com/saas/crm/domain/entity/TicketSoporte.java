package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que mapea la tabla {@code ticket_soporte} para la gestión de incidencias,
 * reclamos y postventa multi-tenant.
 */
@Entity
@Table(name = "ticket_soporte")
@Getter
@Setter
@NoArgsConstructor
public class TicketSoporte {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Tenant al que pertenece el ticket (aislamiento multi-tenant). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    /** Código correlativo legible único por tenant (ej. TCK-2026-001). */
    @Column(name = "numero_ticket", nullable = false, length = 30)
    private String numeroTicket;

    /** Cliente receptor o vinculado al reclamo (opcional). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    /** Orden o pedido transaccional sobre el que se formula el reclamo (opcional). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    /** Agente o usuario de la empresa responsable del seguimiento y resolución. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_asignado_id")
    private Usuario usuarioAsignado;

    @Column(name = "nombre_contacto", nullable = false, length = 150)
    private String nombreContacto;

    @Column(name = "email_contacto", length = 150)
    private String emailContacto;

    @Column(name = "telefono_contacto", length = 40)
    private String telefonoContacto;

    @Column(name = "asunto", nullable = false, length = 200)
    private String asunto;

    @Column(name = "descripcion", nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "respuesta_resolucion", columnDefinition = "TEXT")
    private String respuestaResolucion;

    /** Prioridad del ticket: BAJA, MEDIA, ALTA, URGENTE. */
    @Column(name = "prioridad", nullable = false, length = 20)
    private String prioridad = "MEDIA";

    /** Estado del ciclo de vida: ABIERTO, EN_PROCESO, RESUELTO, CERRADO. */
    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "ABIERTO";

    /** Canal origen: TIENDA_PUBLICA, ADMIN_PEDIDO, DIRECTO. */
    @Column(name = "canal_origen", nullable = false, length = 30)
    private String canalOrigen = "TIENDA_PUBLICA";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "fecha_cierre")
    private LocalDateTime fechaCierre;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.prioridad == null || this.prioridad.isBlank()) {
            this.prioridad = "MEDIA";
        }
        if (this.estado == null || this.estado.isBlank()) {
            this.estado = "ABIERTO";
        }
        if (this.canalOrigen == null || this.canalOrigen.isBlank()) {
            this.canalOrigen = "TIENDA_PUBLICA";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

