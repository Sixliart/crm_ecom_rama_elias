package com.saas.crm.domain.entity;

import com.saas.crm.security.campo.CampoProtegido;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Entidad JPA que mapea la tabla {@code pedido} (ventas/órdenes).
 */
@Entity
@Table(name = "pedido")
@Getter
@Setter
@NoArgsConstructor
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Tenant al que pertenece la orden (aislamiento multi-tenant). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    /** Cliente receptor de la venta (opcional si es venta mostrador anónima). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    /** Sucursal o almacén de despacho. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id")
    private Sucursal sucursal;

    /** Vendedor o usuario que procesó la venta. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendedor_id")
    private Usuario vendedor;

    @Column(name = "numero_pedido", nullable = false, length = 50)
    private String numeroPedido;

    @CampoProtegido("venta.total")
    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @CampoProtegido("venta.utilidad")
    @Column(name = "utilidad", precision = 12, scale = 2)
    private BigDecimal utilidad = BigDecimal.ZERO;

    @Column(name = "estado", nullable = false, length = 50)
    private String estado = "COMPLETADO";

    @CampoProtegido("venta.metodoPago")
    @Column(name = "metodo_pago", nullable = false, length = 50)
    private String metodoPago = "EFECTIVO";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_origen_id")
    private Sucursal sucursalOrigen;

    @Column(name = "canal_origen", nullable = false, length = 20)
    private String canalOrigen = "WEB";

    @Column(name = "session_token", length = 64)
    private String sessionToken;

    @Column(name = "fecha_expiracion_reserva")
    private LocalDateTime fechaExpiracionReserva;

    @Column(name = "nombre_comprador", length = 150)
    private String nombreComprador;

    @Column(name = "email_comprador", length = 150)
    private String emailComprador;

    @Column(name = "telefono_comprador", length = 50)
    private String telefonoComprador;

    @Column(name = "ci_nit_comprador", length = 50)
    private String ciNitComprador;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PedidoDetalle> detalles = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.estado == null) {
            this.estado = "COMPLETADO";
        }
        if (this.total == null) {
            this.total = BigDecimal.ZERO;
        }
        if (this.metodoPago == null || this.metodoPago.isBlank()) {
            this.metodoPago = "EFECTIVO";
        }
    }
}
