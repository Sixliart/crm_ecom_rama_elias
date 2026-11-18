import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { DashboardConfigItem, DashboardWidgetResponse } from '../models/dashboard.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/dashboard`;

/**
 * Servicio Angular para el consumo de métricas en tiempo real y configuración
 * del Dashboard Dinámico multi-tenant para administradores y vendedores.
 */
@Injectable({
  providedIn: 'root'
})
export class DashboardService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene los datos analíticos para un widget específico con rango de fechas opcional.
   */
  getWidgetData(widget: string, fechaInicio?: string, fechaFin?: string): Observable<DashboardWidgetResponse> {
    let params = new HttpParams();
    if (fechaInicio) {
      params = params.set('fechaInicio', fechaInicio);
    }
    if (fechaFin) {
      params = params.set('fechaFin', fechaFin);
    }
    return this.http.get<DashboardWidgetResponse>(`${API_BASE}/${widget}`, { params });
  }

  /**
   * Obtiene la configuración ordenada y estado de visibilidad de widgets del usuario activo.
   */
  getConfig(): Observable<DashboardConfigItem[]> {
    return this.http.get<DashboardConfigItem[]>(`${API_BASE}/config`);
  }

  /**
   * Guarda las preferencias de orden y activación de widgets del usuario.
   */
  saveConfig(items: DashboardConfigItem[]): Observable<DashboardConfigItem[]> {
    return this.http.put<DashboardConfigItem[]>(`${API_BASE}/config`, items);
  }

  /**
   * Lista el catálogo general de widgets y sus permisos según el rol actual.
   */
  getCatalogo(): Observable<DashboardConfigItem[]> {
    return this.http.get<DashboardConfigItem[]>(`${API_BASE}/widgets`);
  }
}

