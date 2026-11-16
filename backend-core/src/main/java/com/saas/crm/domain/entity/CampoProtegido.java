package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Catálogo de campos protegidos del sistema susceptibles a control de permisos granular.
 */
@Entity
@Table(name = "campo_protegido")
@Getter
@Setter
@NoArgsConstructor
public class CampoProtegido {

    /**
     * Clave única del campo protegido (e.g. "producto.precioCosto", "cliente.telefono").
     */
    @Id
    @Column(name = "clave", nullable = false, length = 100)
    private String clave;

    /**
     * Recurso o entidad funcional a la que pertenece (e.g. "producto", "venta", "cliente", "empleado").
     */
    @Column(name = "recurso", nullable = false, length = 50)
    private String recurso;

    /**
     * Etiqueta humana para mostrar en la interfaz de usuario.
     */
    @Column(name = "etiqueta", nullable = false, length = 100)
    private String etiqueta;

    /**
     * Si es sensible, su valor por defecto cuando no exista una regla en permiso_campo será OCULTO.
     * Si no es sensible, su valor por defecto será EDICION.
     */
    @Column(name = "sensible", nullable = false)
    private Boolean sensible = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public CampoProtegido(String clave, String recurso, String etiqueta, Boolean sensible) {
        this.clave = clave;
        this.recurso = recurso;
        this.etiqueta = etiqueta;
        this.sensible = sensible != null ? sensible : false;
        this.createdAt = LocalDateTime.now();
    }
}

