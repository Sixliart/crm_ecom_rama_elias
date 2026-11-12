package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA que mapea el despacho y seguimiento de envíos de un pedido e-commerce.
 */
@Entity
@Table(name = "envio")
@Getter
@Setter
@NoArgsConstructor
public class Envio {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @Column(name = "modalidad", nullable = false, length = 30)
    private String modalidad; // RETIRO_SUCURSAL, DELIVERY_DOMICILIO

    @Column(name = "direccion_destino", columnDefinition = "TEXT")
    private String direccionDestino;

    @Column(name = "guia_tracking", length = 80)
    private String guiaTracking;

    @Column(name = "transportista", length = 100)
    private String transportista;

    @Column(name = "notas_logistica", columnDefinition = "TEXT")
    private String notasLogistica;

    @Column(name = "estado_envio", nullable = false, length = 30)
    private String estadoEnvio = "PENDIENTE"; // PENDIENTE, PREPARACION, EN_CAMINO, ENTREGADO, DEVUELTO, CANCELADO

    @Column(name = "costo_envio", nullable = false, precision = 12, scale = 2)
    private BigDecimal costoEnvio = BigDecimal.ZERO;

    @Column(name = "fecha_despacho")
    private LocalDateTime fechaDespacho;

    @Column(name = "fecha_entrega_estimada")
    private LocalDateTime fechaEntregaEstimada;

    @Column(name = "fecha_entrega_real")
    private LocalDateTime fechaEntregaReal;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.estadoEnvio == null) {
            this.estadoEnvio = "PENDIENTE";
        }
        if (this.costoEnvio == null) {
            this.costoEnvio = BigDecimal.ZERO;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
