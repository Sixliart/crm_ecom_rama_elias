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
import { API_BASE_V1 } from '../util';

export { DEFAULT_PRIMARY, DEFAULT_SECONDARY, DEFAULT_MONEDA };

const API_BASE = `${API_BASE_V1}/admin/tenant/configuracion`;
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
  getConfiguracion(tenantId?: string | null): Observable<TenantConfig> {
    const url = tenantId ? `${API_BASE}?tenantId=${tenantId}` : API_BASE;
    return this.http.get<TenantConfig>(url).pipe(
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
  updateConfiguracion(data: TenantConfigUpdate | Partial<TenantConfig>, tenantId?: string | null): Observable<TenantConfig> {
    const url = tenantId ? `${API_BASE}?tenantId=${tenantId}` : API_BASE;
    return this.http.put<TenantConfig>(url, data).pipe(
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
   * Restaura el tema guardado en localStorage al inicializar la aplicación.
   */
  private restaurarTemaGuardado(): void {
    if (typeof localStorage === 'undefined') return;
    try {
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
