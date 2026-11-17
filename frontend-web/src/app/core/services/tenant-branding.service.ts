import { Injectable, signal, computed, Pipe, PipeTransform, inject } from '@angular/core';

export const DEFAULT_PRIMARY = '#2563eb';
export const DEFAULT_SECONDARY = '#0f172a';
export const DEFAULT_MONEDA = 'BOB';

export const THEME_STORAGE_KEYS = {
  BRAND_PRIMARY: 'tenant_brand_primary',
  BRAND_SECONDARY: 'tenant_brand_secondary',
  ACTIVE_MONEDA: 'tenant_active_moneda',
  THEME_CUSTOM: 'tenant_theme_custom'
} as const;

/**
 * Servicio transversal para la gestión reactiva de la moneda y personalización del Tenant.
 * Expone la señal `moneda` ('BOB', 'USD', 'EUR'), el método de formato `formatearMoneda`
 * y la función para restablecer el tema por defecto del SaaS.
 */
@Injectable({
  providedIn: 'root'
})
export class TenantBrandingService {
  /**
   * Señal reactiva que contiene la moneda activa del tenant.
   * Valor inicial por defecto: 'BOB'.
   */
  readonly moneda = signal<string>(DEFAULT_MONEDA);

  /**
   * Símbolo visual de la moneda activa ($, €, Bs.).
   */
  readonly simboloMoneda = computed<string>(() => {
    switch (this.moneda()) {
      case 'USD':
        return '$';
      case 'EUR':
        return '€';
      case 'BOB':
      default:
        return 'Bs.';
    }
  });

  constructor() {
    this.restaurarMonedaGuardada();
  }

  /**
   * Actualiza la moneda del tenant y la persiste en almacenamiento local.
   *
   * @param nuevaMoneda código de la moneda (BOB, USD, EUR)
   */
  setMoneda(nuevaMoneda: string | null | undefined): void {
    if (!nuevaMoneda) return;
    const cleanMoneda = nuevaMoneda.toUpperCase().trim();
    this.moneda.set(cleanMoneda);
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(THEME_STORAGE_KEYS.ACTIVE_MONEDA, cleanMoneda);
      }
    } catch {
      // Ignorar excepciones de localStorage
    }
  }

  /**
   * Restablece el tema visual CSS y la moneda a los valores globales del SaaS.
   * Limpia el almacenamiento local para evitar fugas de tema entre sesiones o tenants.
   */
  resetearTemaPorDefecto(): void {
    if (typeof document !== 'undefined') {
      document.documentElement.style.setProperty('--brand-primary', DEFAULT_PRIMARY);
      document.documentElement.style.setProperty('--brand-secondary', DEFAULT_SECONDARY);
    }

    this.moneda.set(DEFAULT_MONEDA);

    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.removeItem(THEME_STORAGE_KEYS.BRAND_PRIMARY);
        localStorage.removeItem(THEME_STORAGE_KEYS.BRAND_SECONDARY);
        localStorage.removeItem(THEME_STORAGE_KEYS.ACTIVE_MONEDA);
        localStorage.removeItem(THEME_STORAGE_KEYS.THEME_CUSTOM);
      }
    } catch {
      // Ignorar excepciones de localStorage
    }
  }

  /**
   * Formatea un valor numérico según la moneda activa del tenant.
   * - USD -> `$ ${monto}`
   * - EUR -> `€ ${monto}`
   * - BOB -> `Bs. ${monto}`
   *
   * @param monto cantidad numérica a formatear
   * @return cadena con el símbolo de moneda y monto
   */
  formatearMoneda(monto: number, monedaOverride?: string | null): string {
    const valor = typeof monto === 'number' && !isNaN(monto) ? monto : 0;
    const curr = monedaOverride ? monedaOverride.toUpperCase().trim() : this.moneda();
    switch (curr) {
      case 'USD':
        return `$ ${valor}`;
      case 'EUR':
        return `€ ${valor}`;
      case 'BOB':
      default:
        return `Bs. ${valor}`;
    }
  }

  /**
   * Restaura la moneda configurada desde localStorage si existe una sesión válida de tenant.
   */
  private restaurarMonedaGuardada(): void {
    try {
      if (typeof localStorage !== 'undefined') {
        const sessionStr = localStorage.getItem('user_session');
        if (sessionStr) {
          const session = JSON.parse(sessionStr);
          if (session.rol === 'ROLE_SUPER_ADMIN' || !session.tenantId) {
            this.moneda.set(DEFAULT_MONEDA);
            return;
          }
        } else {
          this.moneda.set(DEFAULT_MONEDA);
          return;
        }

        const saved = localStorage.getItem(THEME_STORAGE_KEYS.ACTIVE_MONEDA);
        if (saved) {
          this.moneda.set(saved);
        }
      }
    } catch {
      // Ignorar excepciones de localStorage
    }
  }
}

/**
 * Pipe standalone `tenantCurrency` que formatee cualquier valor numérico según la moneda activa del tenant
 * o la moneda especificada opcionalmente.
 * Marcado con `pure: false` para responder reactivamente ante cambios en la señal `moneda`.
 */
@Pipe({
  name: 'tenantCurrency',
  standalone: true,
  pure: false
})
export class TenantCurrencyPipe implements PipeTransform {
  private readonly brandingService = inject(TenantBrandingService);

  transform(value: number | string | null | undefined, monedaOverride?: string | null): string {
    if (value === null || value === undefined || value === '') {
      return '';
    }
    const monto = typeof value === 'number' ? value : parseFloat(value);
    if (isNaN(monto)) {
      return '';
    }
    return this.brandingService.formatearMoneda(monto, monedaOverride);
  }
}
