package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Entidad que registra los cambios de estado de un pedido para trazabilidad y línea de tiempo del cliente.
 */
@Entity
@Table(name = "pedido_historial_estado")
@Getter
@Setter
@NoArgsConstructor
public class PedidoHistorialEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(name = "estado", nullable = false, length = 50)
    private String estado;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @PrePersist
    protected void onCreate() {
        if (this.fecha == null) {
            this.fecha = LocalDateTime.now();
        }
    }

    public PedidoHistorialEstado(Tenant tenant, Pedido pedido, String estado, String descripcion) {
        this.tenant = tenant;
        this.pedido = pedido;
        this.estado = estado;
        this.descripcion = descripcion;
        this.fecha = LocalDateTime.now();
    }
}

