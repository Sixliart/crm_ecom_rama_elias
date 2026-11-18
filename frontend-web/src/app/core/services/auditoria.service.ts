import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { BitacoraAuditoria, PageResponse } from '../models/auditoria.models';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/admin/auditoria`;

/**
 * Servicio para consultar la bitácora y eventos de auditoría del sistema.
 * Restringido a ROLE_ADMIN_EMPRESA y ROLE_SUPER_ADMIN.
 */
@Injectable({
  providedIn: 'root'
})
export class AuditoriaService {
  private readonly http = inject(HttpClient);

  /**
   * Obtiene la lista paginada de eventos de auditoría.
   *
   * @param page Número de página (0-indexado)
   * @param size Cantidad de elementos por página
   * @param tenantId Opcional para SuperAdmin
   */
  getAuditoria(page: number = 0, size: number = 20, tenantId?: string): Observable<PageResponse<BitacoraAuditoria>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (tenantId) {
      params = params.set('tenantId', tenantId);
    }

    return this.http.get<PageResponse<BitacoraAuditoria>>(API_BASE, { params });
  }
}
