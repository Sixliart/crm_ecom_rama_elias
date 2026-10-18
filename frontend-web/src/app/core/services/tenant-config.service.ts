import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { TenantConfig, TenantConfigUpdate } from '../models/perfil-config.models';
import {
  TenantBrandingService,
  DEFAULT_PRIMARY,
  DEFAULT_SECONDARY,
  DEFAULT_MONEDA,
  THEME_STORAGE_KEYS
} from './tenant-branding.service';

export { DEFAULT_PRIMARY, DEFAULT_SECONDARY, DEFAULT_MONEDA };

const API_BASE = 'http://localhost:8080/api/v1/admin/tenant/configuracion';
const THEME_STORAGE_KEY = THEME_STORAGE_KEYS.THEME_CUSTOM;

/**
 * Servicio para la configuración corporativa y personalización de marca del tenant.
 * Soporta inyección dinámica de temas CSS (--brand-primary, --brand-secondary).
 */
@Injectable({
  providedIn: 'root'
})
export class TenantConfigService {
  private readonly http = inject(HttpClient);
  private readonly brandingService = inject(TenantBrandingService);

  /** Configuración actual del tenant cargada en memoria */
  readonly configuracion = signal<TenantConfig | null>(null);

  constructor() {
    this.restaurarTemaGuardado();
  }

  /**
   * Obtiene la configuración del tenant actual.
   * Endpoint: GET /api/v1/admin/tenant/configuracion
   */
  getConfiguracion(): Observable<TenantConfig> {
    return this.http.get<TenantConfig>(API_BASE).pipe(
      tap((config) => {
        this.configuracion.set(config);
        if (config.colorPrimario) {
          this.aplicarTema(config.colorPrimario, config.colorSecundario);
        }
        if (config.moneda) {
          this.brandingService.setMoneda(config.moneda);
        }
      })
    );
  }

  /**
   * Actualiza los parámetros del tenant (logo, colores, moneda, etc.).
   * Endpoint: PUT /api/v1/admin/tenant/configuracion
   */
  updateConfiguracion(data: TenantConfigUpdate | Partial<TenantConfig>): Observable<TenantConfig> {
    return this.http.put<TenantConfig>(API_BASE, data).pipe(
      tap((config) => {
        this.configuracion.set(config);
        if (config.colorPrimario) {
          this.aplicarTema(config.colorPrimario, config.colorSecundario);
        }
        if (config.moneda) {
          this.brandingService.setMoneda(config.moneda);
        }
      })
    );
  }

  /**
   * Modifica dinámicamente las variables CSS en :root (document.documentElement).
   * Inyecta --brand-primary y opcionalmente --brand-secondary.
   */
  aplicarTema(colorPrimario?: string | null, colorSecundario?: string | null): void {
    if (typeof document === 'undefined') return;

    const primario = colorPrimario || DEFAULT_PRIMARY;
    const secundario = colorSecundario || DEFAULT_SECONDARY;

    document.documentElement.style.setProperty('--brand-primary', primario);
    document.documentElement.style.setProperty('--brand-secondary', secundario);

    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(
          THEME_STORAGE_KEY,
          JSON.stringify({ colorPrimario: primario, colorSecundario: secundario })
        );
        localStorage.setItem(THEME_STORAGE_KEYS.BRAND_PRIMARY, primario);
        localStorage.setItem(THEME_STORAGE_KEYS.BRAND_SECONDARY, secundario);
      }
    } catch {
      // Ignorar si el storage no está disponible
    }
  }

  /**
   * Restablece el tema visual a los colores por defecto del SaaS y vacía el estado del tenant en memoria.
   */
  resetearTemaPorDefecto(): void {
    this.configuracion.set(null);
    this.brandingService.resetearTemaPorDefecto();
  }

  /**
   * Restaura el tema guardado en localStorage al inicializar la aplicación sólo si hay una sesión válida con tenant.
   */
  private restaurarTemaGuardado(): void {
    if (typeof localStorage === 'undefined') return;
    try {
      const sessionStr = localStorage.getItem('user_session');
      if (sessionStr) {
        const session = JSON.parse(sessionStr);
        if (session.rol === 'ROLE_SUPER_ADMIN' || !session.tenantId) {
          this.resetearTemaPorDefecto();
          return;
        }
      } else {
        this.resetearTemaPorDefecto();
        return;
      }

      const saved = localStorage.getItem(THEME_STORAGE_KEY);
      if (saved) {
        const theme = JSON.parse(saved);
        this.aplicarTema(theme.colorPrimario, theme.colorSecundario);
      }
    } catch {
      // Ignorar errores de parseo
    }
  }
}
