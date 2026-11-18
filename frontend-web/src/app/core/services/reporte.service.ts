import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  KpisResumenReporte,
  VentasRendimientoReporte,
  CrmFunnelReporte,
  ClvRankingReporte,
  ReporteRespuesta,
  ReporteConsultaParametros
} from '../models/reporte.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/admin/reportes`;
const API_ASISTENTE = `${API_BASE_V1}/reportes`;
const API_DEMO = `${API_BASE_V1}/admin/demo-data`;

/**
 * Servicio Angular para el consumo del Módulo 7 de Reportes y Analítica Comercial.
 *
 * Conecta con el Backend Core en Spring Boot (`http://localhost:8080/api/v1/admin/reportes`),
 * el cual actúa como proxy seguro hacia el microservicio FastAPI en el puerto 8000,
 * garantizando la resolución del tenant y la validación de roles (`ADMIN_EMPRESA`, `SUPER_ADMIN`).
 */
@Injectable({
  providedIn: 'root'
})
export class ReporteService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene los KPIs ejecutivos resumidos del mes actual.
   *
   * GET /api/v1/admin/reportes/kpis-resumen
   */
  getKpisResumen(tenantId?: string): Observable<KpisResumenReporte> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<KpisResumenReporte>(`${API_BASE}/kpis-resumen`, { params });
  }

  /**
   * Obtiene el análisis de ventas cronológico, ventas por sucursales y productos más vendidos.
   *
   * GET /api/v1/admin/reportes/ventas-rendimiento?fechaInicio=...&fechaFin=...
   *
   * @param fechaInicio Formato ISO YYYY-MM-DD (opcional)
   * @param fechaFin Formato ISO YYYY-MM-DD (opcional)
   * @param tenantId UUID opcional para SuperAdmin
   */
  getVentasRendimiento(
    fechaInicio?: string,
    fechaFin?: string,
    tenantId?: string
  ): Observable<VentasRendimientoReporte> {
    let params = new HttpParams();
    if (fechaInicio) {
      params = params.set('fechaInicio', fechaInicio);
    }
    if (fechaFin) {
      params = params.set('fechaFin', fechaFin);
    }
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<VentasRendimientoReporte>(`${API_BASE}/ventas-rendimiento`, { params });
  }

  /**
   * Obtiene el embudo comercial (CRM Funnel) con distribución y porcentajes por estado.
   *
   * GET /api/v1/admin/reportes/crm-funnel
   */
  getCrmFunnel(tenantId?: string): Observable<CrmFunnelReporte> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<CrmFunnelReporte>(`${API_BASE}/crm-funnel`, { params });
  }

  /**
   * Obtiene el ranking de Customer Lifetime Value (CLV) con total de órdenes acumuladas.
   *
   * GET /api/v1/admin/reportes/clv?limit=...
   *
   * @param limit Cantidad máxima de clientes a retornar (default: 10)
   * @param tenantId UUID opcional para SuperAdmin
   */
  getClv(limit: number = 10, tenantId?: string): Observable<ClvRankingReporte> {
    let params = new HttpParams().set('limit', limit.toString());
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<ClvRankingReporte>(`${API_BASE}/clv`, { params });
  }

  /**
   * Consulta el asistente analítico de reportes por lenguaje natural (texto o voz transcrita).
   *
   * POST /api/reportes/consultar
   *
   * @param texto Consulta en lenguaje natural (ej. "Ventas de los últimos 30 días")
   */
  consultarReporteAsistente(texto: string): Observable<ReporteRespuesta> {
    return this.http.post<ReporteRespuesta>(`${API_ASISTENTE}/consultar`, { texto });
  }

  /**
   * Exporta un reporte generado a formato PDF o Excel XLSX.
   *
   * POST /api/reportes/exportar?formato=pdf|xlsx
   *
   * @param parametros Parámetros estructurados devueltos en la consulta previa
   * @param formato 'pdf' o 'xlsx'
   */
  exportarReporte(parametros: ReporteConsultaParametros, formato: 'pdf' | 'xlsx'): Observable<Blob> {
    const params = new HttpParams().set('formato', formato);
    return this.http.post(`${API_ASISTENTE}/exportar`, parametros, {
      params,
      responseType: 'blob'
    });
  }

  /**
   * Genera en lote ~5,000 registros demo en la base de datos para el tenant activo.
   *
   * POST /api/v1/admin/demo-data/generar?pedidos=5000
   */
  generarDatosDemo(pedidos: number = 5000): Observable<any> {
    const params = new HttpParams().set('pedidos', pedidos.toString());
    return this.http.post(`${API_DEMO}/generar`, {}, { params });
  }

  /**
   * Elimina todos los registros de demostración generados previamente en el tenant.
   *
   * DELETE /api/v1/admin/demo-data/limpiar
   */
  limpiarDatosDemo(): Observable<any> {
    return this.http.delete(`${API_DEMO}/limpiar`);
  }
}
