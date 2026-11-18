import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ClienteAdminList,
  ClienteAdminDetail,
  ClienteAdminEstadisticas,
  ClienteAdminCreateRequest,
  ClienteAdminUpdateRequest
} from '../models/cliente-admin.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/admin/clientes`;

@Injectable({ providedIn: 'root' })
export class ClienteAdminService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene la lista de clientes con soporte para búsqueda y filtrado de estado/tipo.
   */
  getClientes(search?: string, filtro: string = 'TODOS'): Observable<ClienteAdminList[]> {
    let params = new HttpParams().set('filtro', filtro);
    if (search && search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<ClienteAdminList[]>(API_BASE, { params });
  }

  /**
   * Obtiene el perfil detallado y el historial completo de pedidos del cliente.
   */
  getClienteDetalle(id: string): Observable<ClienteAdminDetail> {
    return this.http.get<ClienteAdminDetail>(`${API_BASE}/${id}`);
  }

  /**
   * Obtiene las métricas y KPIs globales del módulo de clientes.
   */
  getEstadisticas(): Observable<ClienteAdminEstadisticas> {
    return this.http.get<ClienteAdminEstadisticas>(`${API_BASE}/estadisticas`);
  }

  /**
   * Registra manualmente un cliente desde el panel administrativo.
   */
  crearCliente(req: ClienteAdminCreateRequest): Observable<ClienteAdminList> {
    return this.http.post<ClienteAdminList>(API_BASE, req);
  }

  /**
   * Actualiza la información de un cliente existente.
   */
  actualizarCliente(id: string, req: ClienteAdminUpdateRequest): Observable<ClienteAdminList> {
    return this.http.put<ClienteAdminList>(`${API_BASE}/${id}`, req);
  }

  /**
   * Activa o desactiva un cliente.
   */
  cambiarEstado(id: string, activo: boolean): Observable<{ mensaje: string; activo: boolean }> {
    const params = new HttpParams().set('activo', activo);
    return this.http.patch<{ mensaje: string; activo: boolean }>(`${API_BASE}/${id}/estado`, {}, { params });
  }

  /**
   * Elimina o desactiva el cliente en el sistema.
   */
  eliminarCliente(id: string): Observable<{ mensaje: string }> {
    return this.http.delete<{ mensaje: string }>(`${API_BASE}/${id}`);
  }
}
