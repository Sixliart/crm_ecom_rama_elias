import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ValidacionImportacionResponse,
  ResultadoImportacionResponse,
  HistorialImportacion,
} from '../models/importacion.models';
import { API_BASE_V1 } from '../util';

const BASE = `${API_BASE_V1}/admin/importacion`;

@Injectable({ providedIn: 'root' })
export class ImportacionService {
  private readonly http = inject(HttpClient);

  /**
   * Descarga la plantilla CSV con el encabezado unificado y registros de ejemplo.
   */
  descargarPlantilla(): Observable<Blob> {
    return this.http.get(`${BASE}/plantilla`, {
      responseType: 'blob',
    });
  }

  /**
   * Procesa el archivo en modo simulación (Dry Run).
   * Retorna errores, advertencias y conteo por entidad sin guardar nada.
   */
  validarCsv(archivo: File): Observable<ValidacionImportacionResponse> {
    const formData = new FormData();
    formData.append('archivo', archivo);
    return this.http.post<ValidacionImportacionResponse>(`${BASE}/validar`, formData);
  }

  /**
   * Ejecuta la importación transaccional con modo 'AGREGAR' o 'REEMPLAZAR'.
   */
  ejecutarImportacion(
    archivo: File,
    modo: 'AGREGAR' | 'REEMPLAZAR'
  ): Observable<ResultadoImportacionResponse> {
    const formData = new FormData();
    formData.append('archivo', archivo);
    formData.append('modo', modo);
    return this.http.post<ResultadoImportacionResponse>(`${BASE}/ejecutar`, formData);
  }

  /**
   * Recupera el historial de auditoría de importaciones del tenant.
   */
  getHistorial(): Observable<HistorialImportacion[]> {
    return this.http.get<HistorialImportacion[]>(`${BASE}/historial`);
  }
}

