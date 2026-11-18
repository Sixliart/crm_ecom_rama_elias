import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap, catchError, of } from 'rxjs';
import {
  CampoProtegido,
  MatrizPermisosCampoResponse,
  NivelPermisoCampo,
  PermisoCampoItem
} from '../models/permiso-campo.models';
import { API_BASE_GLOGAL } from '../util';

const API_URL = `${API_BASE_GLOGAL}/api/permisos/campos`;

@Injectable({
  providedIn: 'root'
})
export class PermisoCampoService {
  private readonly http = inject(HttpClient);

  // ─── Estado reactivo mediante Signals ───────────────────────────────────────
  private readonly _misPermisos = signal<Record<string, NivelPermisoCampo>>({});
  private readonly _cargando = signal<boolean>(false);

  /** Permisos de campo efectivos del usuario actual (clave -> nivel) */
  readonly misPermisos = this._misPermisos.asReadonly();
  readonly cargando = this._cargando.asReadonly();

  constructor() {
    this.cargarMisPermisos();
  }

  /**
   * Consulta al endpoint GET /api/permisos/campos/me y actualiza el signal reactivo.
   */
  cargarMisPermisos(): Observable<Record<string, NivelPermisoCampo>> {
    this._cargando.set(true);
    return this.http.get<Record<string, NivelPermisoCampo>>(`${API_URL}/me`).pipe(
      tap((permisos) => {
        this._misPermisos.set(permisos || {});
        this._cargando.set(false);
      }),
      catchError((err) => {
        // Fallback defensivo si no está autenticado o la llamada falla
        this._cargando.set(false);
        return of({});
      })
    );
  }

  /**
   * Obtiene la matriz completa de roles × campos protegidos para administración del tenant.
   */
  getMatriz(tenantId?: string): Observable<MatrizPermisosCampoResponse> {
    const params = tenantId ? `?tenantId=${tenantId}` : '';
    return this.http.get<MatrizPermisosCampoResponse>(`${API_URL}${params}`);
  }

  /**
   * Guarda o actualiza masivamente las asignaciones de permisos a nivel de campo (admin only).
   */
  guardarPermisos(actualizaciones: PermisoCampoItem[], tenantId?: string): Observable<MatrizPermisosCampoResponse> {
    const params = tenantId ? `?tenantId=${tenantId}` : '';
    return this.http.put<MatrizPermisosCampoResponse>(`${API_URL}${params}`, actualizaciones).pipe(
      tap(() => {
        // Recargar mis propios permisos por si cambió el rol del usuario actual
        this.cargarMisPermisos().subscribe();
      })
    );
  }

  // ─── Métodos de consulta de permisos para vistas e inputs ───────────────────

  /**
   * Retorna el nivel de acceso para la clave dada ('OCULTO', 'LECTURA' o 'EDICION').
   */
  getNivel(clave: string): NivelPermisoCampo {
    const nivel = this._misPermisos()[clave];
    if (nivel) {
      return nivel;
    }
    // Si no está registrado en el mapa pero es un campo conocido, fallback defensivo
    return 'EDICION';
  }

  /**
   * true si el usuario tiene permiso para visualizar el campo (LECTURA o EDICIÓN).
   */
  puedeVer(clave: string): boolean {
    const nivel = this.getNivel(clave);
    return nivel === 'LECTURA' || nivel === 'EDICION';
  }

  /**
   * true si el usuario tiene permiso para modificar el campo (EDICIÓN).
   */
  puedeEditar(clave: string): boolean {
    return this.getNivel(clave) === 'EDICION';
  }

  /**
   * true si el campo está completamente oculto para el usuario actual.
   */
  esOculto(clave: string): boolean {
    return this.getNivel(clave) === 'OCULTO';
  }

  /**
   * true si el usuario solo puede ver el campo pero NO modificarlo (solo lectura).
   */
  esSoloLectura(clave: string): boolean {
    return this.getNivel(clave) === 'LECTURA';
  }
}

