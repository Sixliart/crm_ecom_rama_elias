package com.saas.crm.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "permiso")
@Getter
@Setter
@NoArgsConstructor
public class Permiso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Integer id;

    @Column(name = "codigo", nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String descripcion;

    // Campos derivados del código para agrupación en frontend
    // Ejemplo: "crm_leads.view" -> modulo="crm_leads", accion="view"
    public String getModulo() {
        if (codigo == null || !codigo.contains(".")) return "general";
        return codigo.substring(0, codigo.lastIndexOf("."));
    }

    public String getAccion() {
        if (codigo == null || !codigo.contains(".")) return codigo;
        return codigo.substring(codigo.lastIndexOf(".") + 1);
    }
}
