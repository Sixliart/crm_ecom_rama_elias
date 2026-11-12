package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidad JPA para el registro histórico de movimientos de inventario (Kardex).
 * Registra entradas, salidas, ventas, anulaciones y transferencias entre sucursales.
 */
@Entity
@Table(name = "movimiento_inventario")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Tenant al que pertenece el movimiento (aislamiento multi-tenant). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    /** Sucursal / Almacén donde ocurre el movimiento físico de inventario. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    /** Variante de producto afectada. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variante_producto_id", nullable = false)
    private VarianteProducto varianteProducto;

    /** Usuario que ejecutó o autorizó la operación (nullable para e-commerce o procesos automáticos). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    /**
     * Tipo de movimiento:
     * 'ENTRADA_MANUAL', 'SALIDA_MANUAL', 'VENTA', 'ANULACION_VENTA',
     * 'TRANSFERENCIA_SALIDA', 'TRANSFERENCIA_ENTRADA'.
     */
    @Column(name = "tipo_movimiento", nullable = false, length = 30)
    private String tipoMovimiento;

    /** Cantidad de unidades involucradas (siempre positiva; el signo lo define el tipo de movimiento). */
    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    /** Saldo físico antes de la operación. */
    @Column(name = "stock_anterior", nullable = false)
    private int stockAnterior;

    /** Saldo físico después de la operación. */
    @Column(name = "stock_nuevo", nullable = false)
    private int stockNuevo;

    /** Referencia del documento que origina el movimiento (ej. 'PED-2026-0015', 'TRASP-1731420000', 'AJUSTE-MANUAL'). */
    @Column(name = "referencia_documento", length = 100)
    private String referenciaDocumento;

    /** Justificación o motivo del movimiento. */
    @Column(name = "motivo", length = 255)
    private String motivo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

