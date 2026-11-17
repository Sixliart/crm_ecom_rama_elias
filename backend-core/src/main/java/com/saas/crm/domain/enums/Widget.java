package com.saas.crm.domain.enums;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * Catálogo estricto de widgets disponibles para el Dashboard dinámico
 * del panel de administración y vendedores en la plataforma multi-tenant.
 */
public enum Widget {

    BALANCE_DEL_MES(
            "BALANCE_DEL_MES",
            "Balance del Mes",
            "Ingresos facturados, pedidos completados y balance financiero del período en curso.",
            "kpi",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    VENTAS_HOY_VS_AYER(
            "VENTAS_HOY_VS_AYER",
            "Ventas Hoy vs Ayer",
            "Comparativa en tiempo real de facturación y volumen de pedidos entre hoy y ayer con porcentaje de variación.",
            "kpi-comparison",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    TICKET_PROMEDIO(
            "TICKET_PROMEDIO",
            "Ticket Promedio",
            "Monto promedio generado por pedido completado y comparación contra el ciclo previo.",
            "kpi",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    MARGEN_POR_PRODUCTO(
            "MARGEN_POR_PRODUCTO",
            "Margen por Producto",
            "Análisis de rentabilidad bruta (ingresos vs costos de adquisición/producción) por artículo.",
            "chart-bar",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    TOP_PRODUCTOS(
            "TOP_PRODUCTOS",
            "Top Productos Más Vendidos",
            "Ranking de los productos con mayor volumen de unidades vendidas y facturación total.",
            "chart-bar",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    PRODUCTOS_MAS_REEMBOLSADOS(
            "PRODUCTOS_MAS_REEMBOLSADOS",
            "Productos con Más Reembolsos",
            "Monitoreo de artículos devueltos, órdenes canceladas o solicitudes de reembolso.",
            "table",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    STOCK_BAJO(
            "STOCK_BAJO",
            "Alertas de Stock Bajo",
            "Variantes e inventario en sucursales cuyo stock disponible es igual o inferior al punto de reorden.",
            "table",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    PRODUCTOS_SIN_VENTAS_30_DIAS(
            "PRODUCTOS_SIN_VENTAS_30_DIAS",
            "Productos sin Ventas (30 Días)",
            "Inventario inactivo o estancado (Dead Stock) sin transacciones en el último mes.",
            "table",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    VENTAS_POR_VENDEDOR(
            "VENTAS_POR_VENDEDOR",
            "Ventas por Vendedor",
            "Desempeño y volumen comercial consolidado por cada miembro del equipo de ventas.",
            "chart-bar",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    PEDIDOS_POR_ESTADO(
            "PEDIDOS_POR_ESTADO",
            "Pedidos por Estado",
            "Distribución porcentual de órdenes según su estado operativo (Completado, Pendiente, Cancelado).",
            "chart-doughnut",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    );

    private final String codigo;
    private final String titulo;
    private final String descripcion;
    private final String tipoVisual;
    private final Set<String> rolesPermitidos;

    Widget(String codigo, String titulo, String descripcion, String tipoVisual, Set<String> rolesPermitidos) {
        this.codigo = codigo;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.tipoVisual = tipoVisual;
        this.rolesPermitidos = rolesPermitidos;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getTipoVisual() {
        return tipoVisual;
    }

    public Set<String> getRolesPermitidos() {
        return rolesPermitidos;
    }

    /**
     * Valida si el rol especificado tiene autorización para visualizar este widget.
     * Super Admin tiene acceso total por defecto.
     */
    public boolean esPermitidoParaRol(String rol) {
        if (rol == null) {
            return false;
        }
        String cleanRole = rol.startsWith("ROLE_") ? rol : "ROLE_" + rol;
        return "ROLE_SUPER_ADMIN".equalsIgnoreCase(cleanRole) || rolesPermitidos.contains(cleanRole);
    }

    /**
     * Búsqueda flexible por nombre o slug (insensible a mayúsculas/minúsculas y guiones).
     */
    public static Optional<Widget> fromString(String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        String normalizado = valor.trim().toUpperCase()
                .replace("-", "_")
                .replace(" ", "_");

        return Arrays.stream(values())
                .filter(w -> w.name().equalsIgnoreCase(normalizado) || w.codigo.equalsIgnoreCase(normalizado))
                .findFirst();
    }
}

