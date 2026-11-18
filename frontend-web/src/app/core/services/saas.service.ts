import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  SaasDashboardMetricas,
  PlanSaaSAdmin,
  PlanSaaSSaveRequest,
  PagoSaaS,
  SimularPagoSaaSRequest,
} from '../models/saas.models';
import { Tenant } from '../models/tenant.models';
import { API_BASE_V1 } from '../util';

const API_BASE = API_BASE_V1;

@Injectable({ providedIn: 'root' })
export class SaasService {
  private readonly http = inject(HttpClient);

  // ─── Dashboard SaaS Ejecutivo ──────────────────────────────────────────────
  getDashboardMetricas(): Observable<SaasDashboardMetricas> {
    return this.http.get<SaasDashboardMetricas>(`${API_BASE}/saas/dashboard/metricas`);
  }

  // ─── CRUD Planes Comerciales SaaS ──────────────────────────────────────────
  getPlanes(todos: boolean = true): Observable<PlanSaaSAdmin[]> {
    return this.http.get<PlanSaaSAdmin[]>(`${API_BASE}/planes?todos=${todos}`);
  }

  crearPlan(data: PlanSaaSSaveRequest): Observable<PlanSaaSAdmin> {
    return this.http.post<PlanSaaSAdmin>(`${API_BASE}/planes`, data);
  }

  actualizarPlan(id: number, data: PlanSaaSSaveRequest): Observable<PlanSaaSAdmin> {
    return this.http.put<PlanSaaSAdmin>(`${API_BASE}/planes/${id}`, data);
  }

  toggleActivoPlan(id: number): Observable<PlanSaaSAdmin> {
    return this.http.patch<PlanSaaSAdmin>(`${API_BASE}/planes/${id}/toggle-activo`, {});
  }

  eliminarPlan(id: number): Observable<void> {
    return this.http.delete<void>(`${API_BASE}/planes/${id}`);
  }

  // ─── Gestión Comercial de Tenants ──────────────────────────────────────────
  cambiarEstadoTenant(id: string, estado?: string, activo?: boolean): Observable<Tenant> {
    const params: Record<string, string> = {};
    if (estado !== undefined) params['estado'] = estado;
    if (activo !== undefined) params['activo'] = String(activo);
    return this.http.patch<Tenant>(`${API_BASE}/tenants/${id}/estado`, null, { params });
  }

  cambiarPlanTenant(id: string, planSaaSId: number, diasVigenciaAdicionales?: number): Observable<Tenant> {
    return this.http.put<Tenant>(`${API_BASE}/tenants/${id}/plan`, {
      planSaaSId,
      diasVigenciaAdicionales: diasVigenciaAdicionales || 0,
    });
  }

  // ─── Facturación y Pagos de Suscripción ─────────────────────────────────────
  getFacturacion(): Observable<PagoSaaS[]> {
    return this.http.get<PagoSaaS[]>(`${API_BASE}/saas/facturacion`);
  }

  simularPago(data: SimularPagoSaaSRequest): Observable<PagoSaaS> {
    return this.http.post<PagoSaaS>(`${API_BASE}/saas/facturacion/simular`, data);
  }
}

