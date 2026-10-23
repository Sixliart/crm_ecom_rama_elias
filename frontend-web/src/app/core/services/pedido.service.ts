import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PedidoList, PedidoDetail } from '../models/pedido.models';

const API_BASE = 'http://localhost:8080/api/v1/admin/pedidos';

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
}
