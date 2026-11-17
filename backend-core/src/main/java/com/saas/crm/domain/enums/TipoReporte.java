package com.saas.crm.domain.enums;

import java.util.Set;

/**
 * Lista blanca estricta (enum whitelist) de tipos de reportes autorizados.
 *
 * <p>Define los permisos según el rol del usuario (ADMIN_EMPRESA / SUPER_ADMIN vs VENDEDOR)
 * para garantizar que un vendedor nunca acceda a métricas globales o sensibles del tenant.</p>
 */
public enum TipoReporte {

    VENTAS_POR_FECHA(
            "Evolución de Ventas",
            "Muestra el comportamiento cronológico de ventas y pedidos en un rango de fechas.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    TOP_PRODUCTOS(
            "Top Productos Más Vendidos",
            "Muestra el ranking de artículos con mayor cantidad vendida y recaudación total.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    PEDIDOS_RECIENTES(
            "Listado de Pedidos y Ventas",
            "Muestra el detalle cronológico de pedidos, clientes y montos facturados.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    CRM_FUNNEL(
            "Embudo Comercial CRM",
            "Muestra la conversión de prospectos (leads) clasificados por etapa del pipeline.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    ),

    KPIS_RESUMEN(
            "Resumen Ejecutivo de KPIs",
            "Muestra indicadores clave de rendimiento general de la empresa (facturación, ticket promedio, clientes).",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    VENTAS_POR_SUCURSAL(
            "Ventas por Sucursal",
            "Muestra la participación comercial comparativa entre distintas sucursales de la empresa.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    TOP_CLIENTES_CLV(
            "Ranking de Clientes por CLV",
            "Muestra los clientes de mayor valor acumulado histórico (Customer Lifetime Value).",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN")
    ),

    CONSULTA_LIBRE(
            "Consulta Dinámica con IA",
            "Consulta analítica flexible asistida por inteligencia artificial en lenguaje natural.",
            Set.of("ROLE_ADMIN_EMPRESA", "ROLE_SUPER_ADMIN", "ROLE_VENDEDOR")
    );

    private final String titulo;
    private final String descripcion;
    private final Set<String> rolesPermitidos;

    TipoReporte(String titulo, String descripcion, Set<String> rolesPermitidos) {
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.rolesPermitidos = rolesPermitidos;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Set<String> getRolesPermitidos() {
        return rolesPermitidos;
    }

    /**
     * Valida si un rol específico tiene autorización para consultar este tipo de reporte.
     *
     * @param rol rol del usuario (ej. ROLE_ADMIN_EMPRESA, ROLE_VENDEDOR)
     * @return true si el rol está autorizado
     */
    public boolean esPermitidoParaRol(String rol) {
        if (rol == null) {
            return false;
        }
        String cleanRole = rol.startsWith("ROLE_") ? rol : "ROLE_" + rol;
        return rolesPermitidos.contains(cleanRole) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(cleanRole);
    }
}

