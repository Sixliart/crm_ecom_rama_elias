import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { UsuarioPerfil, UsuarioPerfilUpdate, CambiarPassword } from '../models/perfil-config.models';
import { AuthService } from './auth.service';
import { API_BASE_V1 } from '../util';

const API_BASE = `${API_BASE_V1}/usuarios/me`;

/**
 * Servicio para consultar y actualizar el perfil del usuario autenticado,
 * así como ejecutar el cambio seguro de contraseña.
 */
@Injectable({
  providedIn: 'root'
})
export class UsuarioPerfilService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);

  /**
   * Obtiene el perfil completo del usuario autenticado.
   * Endpoint: GET /api/v1/usuarios/me
   */
  getPerfil(): Observable<UsuarioPerfil> {
    return this.http.get<UsuarioPerfil>(API_BASE);
  }

  /**
   * Actualiza los datos personales (nombre, cargo, teléfono, avatar).
   * Sincroniza la señal del usuario en AuthService para reflejarse en tiempo real.
   * Endpoint: PUT /api/v1/usuarios/me
   */
  updatePerfil(data: UsuarioPerfilUpdate): Observable<UsuarioPerfil> {
    return this.http.put<UsuarioPerfil>(API_BASE, data).pipe(
      tap((perfil) => {
        this.authService.updateSessionProfile({
          nombreCompleto: perfil.nombreCompleto,
          avatarUrl: perfil.avatarUrl
        });
      })
    );
  }

  /**
   * Alias de updatePerfil para compatibilidad.
   */
  actualizarPerfil(data: UsuarioPerfilUpdate): Observable<UsuarioPerfil> {
    return this.updatePerfil(data);
  }

  /**
   * Ejecuta el cambio seguro de contraseña validando la contraseña actual.
   * Endpoint: POST /api/v1/usuarios/me/cambiar-password
   */
  cambiarPassword(data: CambiarPassword): Observable<{ mensaje: string }> {
    return this.http.post<{ mensaje: string }>(`${API_BASE}/cambiar-password`, data);
  }
}
