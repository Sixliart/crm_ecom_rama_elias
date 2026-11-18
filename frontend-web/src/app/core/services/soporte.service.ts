import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  TicketSoporte,
  TicketPublicoCreateRequest,
  TicketAdminCreateRequest,
  TicketUpdateRequest,
  TicketMetricas
} from '../models/soporte.models';
import { API_BASE_V1 } from '../util';

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

const API_ADMIN = `${API_BASE_V1}/admin/soporte`;
const API_TIENDA = `${API_BASE_V1}/tienda`;

@Injectable({
  providedIn: 'root'
})
export class SoporteService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene la lista paginada y filtrable de tickets de soporte administrativo.
   */
  getTickets(filtros?: {
    estado?: string;
    prioridad?: string;
    busqueda?: string;
    page?: number;
    size?: number;
    tenantId?: string;
  }): Observable<PageResponse<TicketSoporte>> {
    let params = new HttpParams();
    if (filtros?.estado && filtros.estado !== 'TODOS') {
      params = params.set('estado', filtros.estado);
    }
    if (filtros?.prioridad && filtros.prioridad !== 'TODAS') {
      params = params.set('prioridad', filtros.prioridad);
    }
    if (filtros?.busqueda && filtros.busqueda.trim()) {
      params = params.set('busqueda', filtros.busqueda.trim());
    }
    if (filtros?.page !== undefined) {
      params = params.set('page', filtros.page.toString());
    }
    if (filtros?.size !== undefined) {
      params = params.set('size', filtros.size.toString());
    }
    if (filtros?.tenantId) {
      params = params.set('tenantId', filtros.tenantId);
    }

    return this.http.get<PageResponse<TicketSoporte>>(`${API_ADMIN}/tickets`, { params });
  }

  /**
   * Consulta un ticket específico por su identificador único.
   */
  getTicketPorId(id: string, tenantId?: string): Observable<TicketSoporte> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<TicketSoporte>(`${API_ADMIN}/tickets/${id}`, { params });
  }

  /**
   * Crea un ticket internamente desde el backoffice (directo o desde una orden).
   */
  crearTicketAdmin(data: TicketAdminCreateRequest, tenantId?: string): Observable<TicketSoporte> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.post<TicketSoporte>(`${API_ADMIN}/tickets`, data, { params });
  }

  /**
   * Actualiza el estado, prioridad, agente responsable o resolución del ticket.
   */
  actualizarTicket(id: string, data: TicketUpdateRequest, tenantId?: string): Observable<TicketSoporte> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.patch<TicketSoporte>(`${API_ADMIN}/tickets/${id}`, data, { params });
  }

  /**
   * Consulta las métricas cuantitativas para el panel de KPI.
   */
  getMetricas(tenantId?: string): Observable<TicketMetricas> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<TicketMetricas>(`${API_ADMIN}/metricas`, { params });
  }

  /**
   * Envía un reclamo o ticket público desde la tienda o portal de rastreo.
   */
  crearTicketPublico(slug: string, data: TicketPublicoCreateRequest): Observable<TicketSoporte> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : 'acmecorp';
    return this.http.post<TicketSoporte>(`${API_TIENDA}/${cleanSlug}/soporte/tickets`, data);
  }
}

