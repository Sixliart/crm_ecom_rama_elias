import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PedidoList, PedidoDetail, PedidoCreateRequest, EnvioUpdateRequest } from '../models/pedido.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/admin/pedidos`;

@Injectable({
  providedIn: 'root'
})
export class PedidoService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene la lista de pedidos del tenant autenticado.
   *
   * GET /api/v1/admin/pedidos
   */
  getPedidos(tenantId?: string): Observable<PedidoList[]> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<PedidoList[]>(API_BASE, { params });
  }

  /**
   * Obtiene el detalle completo de una orden con sus líneas de productos asociadas.
   *
   * GET /api/v1/admin/pedidos/{id}
   */
  getPedidoPorId(id: string, tenantId?: string): Observable<PedidoDetail> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.get<PedidoDetail>(`${API_BASE}/${id}`, { params });
  }

  /**
   * Registra un nuevo pedido transaccional / venta de mostrador.
   *
   * POST /api/v1/admin/pedidos
   */
  crearPedido(data: PedidoCreateRequest, tenantId?: string): Observable<PedidoDetail> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.post<PedidoDetail>(API_BASE, data, { params });
  }

  /**
   * Cancela/Anula una orden y revierte automáticamente el inventario físico al almacén.
   *
   * PATCH /api/v1/admin/pedidos/{id}/cancelar
   */
  cancelarPedido(id: string, tenantId?: string): Observable<PedidoDetail> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.patch<PedidoDetail>(`${API_BASE}/${id}/cancelar`, {}, { params });
  }

  /**
   * Actualiza el estado y datos de despacho logístico de un pedido.
   *
   * PATCH /api/v1/admin/pedidos/{id}/envio
   */
  actualizarEnvio(id: string, data: EnvioUpdateRequest, tenantId?: string): Observable<PedidoDetail> {
    let params = new HttpParams();
    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }
    return this.http.patch<PedidoDetail>(`${API_BASE}/${id}/envio`, data, { params });
  }
}
