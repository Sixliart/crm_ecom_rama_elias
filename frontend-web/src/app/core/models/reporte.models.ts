/**
 * Modelos TypeScript para el Módulo 7 de Reportes y Analítica Comercial Multi-Tenant.
 *
 * Mapea las estructuras devueltas por el controlador proxy de Spring Boot
 * (com.saas.crm.dto.reporte.*) originadas en el microservicio FastAPI.
 */

export interface KpisResumenReporte {
  total_facturado_mes: number;
  pedidos_totales: number;
  leads_activos: number;
  tasa_conversion_global: number;
  clientes_totales: number;
  ticket_promedio: number;
}

export interface VentasPorFecha {
  fecha: string; // YYYY-MM-DD
  total_ventas: number;
  cantidad_pedidos: number;
}

export interface VentasPorSucursal {
  sucursal_id: number | null;
  sucursal_nombre: string;
  total_ventas: number;
  cantidad_pedidos: number;
}

export interface TopProductoReporte {
  producto_id: string;
  nombre: string;
  cantidad_vendida: number;
  total_recaudado: number;
}

export interface VentasRendimientoReporte {
  ventas_por_fecha: VentasPorFecha[];
  ventas_por_sucursal: VentasPorSucursal[];
  top_productos: TopProductoReporte[];
  total_ventas_periodo: number;
  total_pedidos_periodo: number;
}

export interface CrmFunnelEtapa {
  estado: 'NUEVO' | 'CONTACTADO' | 'CALIFICADO' | 'CONVERTIDO' | 'DESCALIFICADO' | string;
  conteo: number;
  porcentaje: number;
}

export interface CrmFunnelReporte {
  funnel: CrmFunnelEtapa[];
  total_leads: number;
  leads_convertidos: number;
  tasa_conversion: number;
}

export interface ClienteClvReporte {
  cliente_id: string;
  razon_social: string;
  ci_nit?: string;
  email?: string;
  clv_acumulado: number;
  total_ordenes: number;
  ticket_promedio: number;
}

export interface ClvRankingReporte {
  clientes: ClienteClvReporte[];
  total_clientes: number;
  clv_total: number;
  clv_promedio: number;
}

// ─── Asistente de Reportes por Texto y Voz ─────────────────────────────────

export interface ReporteConsultaParametros {
  tipo: 'VENTAS_POR_FECHA' | 'TOP_PRODUCTOS' | 'PEDIDOS_RECIENTES' | 'CRM_FUNNEL' | 'KPIS_RESUMEN' | 'VENTAS_POR_SUCURSAL' | 'TOP_CLIENTES_CLV' | 'CONSULTA_LIBRE' | string;
  desde?: string | null;
  hasta?: string | null;
  limite?: number | null;
  sqlGenerado?: string | null;
  hmacFirma?: string | null;
  consultaTexto?: string | null;
  conclusion?: string | null;
}

export interface ReporteRespuesta {
  titulo: string;
  columnas: string[];
  filas: string[][];
  parametros?: ReporteConsultaParametros;
  conclusion?: string | null;
}
