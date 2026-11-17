package com.saas.crm.domain.enums;

/**
 * Niveles de acceso para permisos a nivel de campo.
 *
 * <p>Jerarquía de permisos:
 * {@code EDICION} (permite ver y modificar) &gt;
 * {@code LECTURA} (permite únicamente ver) &gt;
 * {@code OCULTO} (completamente omitido de la API y de la vista).</p>
 */
public enum NivelPermisoCampo {
    OCULTO(1),
    LECTURA(2),
    EDICION(3);

    private final int prioridad;

    NivelPermisoCampo(int prioridad) {
        this.prioridad = prioridad;
    }

    public int getPrioridad() {
        return prioridad;
    }

    public boolean permiteLectura() {
        return this == LECTURA || this == EDICION;
    }

    public boolean permiteEdicion() {
        return this == EDICION;
    }

    /**
     * Retorna el nivel más permisivo entre dos niveles dados.
     */
    public static NivelPermisoCampo max(NivelPermisoCampo a, NivelPermisoCampo b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.prioridad >= b.prioridad ? a : b;
    }
}

