import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import {
  TenantPublicInfo,
  TiendaPublicaInfo,
  SucursalInfo,
  CatalogoProducto,
  Carrito,
  AgregarItemRequest,
  ActualizarCantidadRequest,
  CheckoutRequest,
  CheckoutResponse,
  ConfirmarPagoRequest,
  RastreoPedidoPublico
} from '../models/tienda.models';
import { TenantBrandingService } from './tenant-branding.service';

const API_BASE = 'http://localhost:8080/api/v1/tienda';

@Injectable({
  providedIn: 'root'
})
export class TiendaService {
  private readonly http = inject(HttpClient);
  private readonly tenantBrandingService = inject(TenantBrandingService);

  // ──────────────────────────────────────────
  // Estado Reactivo (Angular 18 Signals)
  // ──────────────────────────────────────────

  /** Slug del tenant activo para la tienda pública */
  readonly tenantSlug = signal<string>('acmecorp');

  /** Configuración de marca e identidad corporativa del tenant actual */
  readonly infoTenant = signal<TenantPublicInfo | null>(null);

  /** Session Token segmentado por tenant para invitados y clientes */
  private readonly _sessionToken = signal<string>(this.initSessionToken('acmecorp'));
  readonly sessionToken = this._sessionToken.asReadonly();

  /** Sucursales activas del tenant */
  private readonly _sucursales = signal<SucursalInfo[]>([]);
  readonly sucursales = this._sucursales.asReadonly();

  /** Datos completos públicos del comercio */
  private readonly _tiendaInfo = signal<TiendaPublicaInfo | null>(null);
  readonly tiendaInfo = this._tiendaInfo.asReadonly();

  /** ID de la sucursal seleccionada actualmente */
  private readonly _sucursalSeleccionada = signal<number | null>(null);
  readonly sucursalSeleccionada = this._sucursalSeleccionada.asReadonly();

  /** Carrito de compras actual */
  private readonly _carrito = signal<Carrito | null>(null);
  readonly carrito = this._carrito.asReadonly();

  /** Indicador de carga de operaciones de carrito */
  private readonly _cargandoCarrito = signal<boolean>(false);
  readonly cargandoCarrito = this._cargandoCarrito.asReadonly();

  /** Estado del drawer lateral del carrito */
  private readonly _drawerAbierto = signal<boolean>(false);
  readonly drawerAbierto = this._drawerAbierto.asReadonly();

  /** Cantidad total de productos en la cesta para el badge */
  readonly totalItems = computed(() => this._carrito()?.totalItems ?? 0);

  /** Subtotal acumulado de los productos en la cesta */
  readonly subtotal = computed(() => this._carrito()?.subtotal ?? 0);

  /**
   * Inicializa o recupera el token de sesión segmentado por tenant.
   */
  private initSessionToken(slug: string): string {
    const effectiveSlug = slug ? slug.trim().toLowerCase() : 'acmecorp';
    const key = `session_token_${effectiveSlug}`;
    try {
      if (typeof localStorage !== 'undefined') {
        let token = localStorage.getItem(key);
        if (!token) {
          // Fallback al token general previo si el slug es acmecorp
          const legacyToken = localStorage.getItem('session_token');
          if (legacyToken && effectiveSlug === 'acmecorp') {
            token = legacyToken;
          } else {
            token = typeof crypto !== 'undefined' && crypto.randomUUID
              ? crypto.randomUUID()
              : 'sess-' + Math.random().toString(36).substring(2) + Date.now().toString(36);
          }
          localStorage.setItem(key, token);
        }
        return token;
      }
    } catch {
      // Entorno no navegador o almacenamiento restringido
    }
    return 'sess-' + Math.random().toString(36).substring(2);
  }

  /**
   * Cambia el slug del tenant activo y refresca el session token correspondiente.
   */
  setTenantSlug(slug: string): void {
    const clean = slug ? slug.trim().toLowerCase() : 'acmecorp';
    if (this.tenantSlug() !== clean) {
      this.tenantSlug.set(clean);
      this._sessionToken.set(this.initSessionToken(clean));
      this._carrito.set(null); // Limpiar cesta previa de otro tenant
    }
  }

  private getHeaders(subdominio?: string): HttpHeaders {
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';
    const token = this.initSessionToken(effectiveSlug);
    return new HttpHeaders()
      .set('X-Session-Token', token)
      .set('X-Tenant-Subdomain', effectiveSlug);
  }

  /**
   * Aplica dinámicamente las variables de diseño corporativo (white-label) y moneda.
   */
  aplicarTemaVisual(info: TenantPublicInfo | null): void {
    if (!info) return;
    const primario = info.colorPrimario || '#2563eb';
    const secundario = info.colorSecundario || '#0f172a';
    if (typeof document !== 'undefined') {
      document.documentElement.style.setProperty('--primary-color', primario);
      document.documentElement.style.setProperty('--brand-primary', primario);
      document.documentElement.style.setProperty('--brand-secondary', secundario);
    }
    if (info.moneda) {
      this.tenantBrandingService.setMoneda(info.moneda);
    }
  }

  // ──────────────────────────────────────────
  // Acciones y Métodos Públicos
  // ──────────────────────────────────────────

  setSucursalSeleccionada(sucursalId: number): void {
    this._sucursalSeleccionada.set(sucursalId);
  }

  toggleDrawer(abierto?: boolean): void {
    if (abierto !== undefined) {
      this._drawerAbierto.set(abierto);
    } else {
      this._drawerAbierto.update(v => !v);
    }
  }

  /**
   * Carga la información de marca (branding / white-label) del tenant indicado.
   * GET /api/v1/tienda/{slug}/info
   */
  cargarInfoTenant(slug?: string): Observable<TenantPublicInfo> {
    const effectiveSlug = slug || this.tenantSlug() || 'acmecorp';
    this.setTenantSlug(effectiveSlug);

    return this.http.get<TenantPublicInfo>(`${API_BASE}/${effectiveSlug}/info`, {
      headers: this.getHeaders(effectiveSlug)
    }).pipe(
      tap(info => {
        this.infoTenant.set(info);
        this.aplicarTemaVisual(info);
      })
    );
  }

  /**
   * Carga las sucursales físicas activas del tenant resuelto por slug.
   * GET /api/v1/tienda/{slug}/sucursales
   */
  cargarSucursales(slug?: string): Observable<SucursalInfo[]> {
    const effectiveSlug = slug || this.tenantSlug() || 'acmecorp';
    this.setTenantSlug(effectiveSlug);

    return this.http.get<SucursalInfo[]>(`${API_BASE}/${effectiveSlug}/sucursales`, {
      headers: this.getHeaders(effectiveSlug)
    }).pipe(
      tap(sucs => {
        this._sucursales.set(sucs);
        if (!this._sucursalSeleccionada() && sucs.length > 0) {
          this._sucursalSeleccionada.set(sucs[0].id);
        }
      })
    );
  }

  /**
   * Carga el catálogo público del subdominio de la tienda y sus niveles de stock.
   */
  cargarCatalogo(subdominio: string = 'acmecorp', sucursalId?: number): Observable<TiendaPublicaInfo> {
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';
    this.setTenantSlug(effectiveSlug);

    let params = new HttpParams();
    if (sucursalId) {
      params = params.set('sucursalId', sucursalId.toString());
    }

    return this.http.get<TiendaPublicaInfo>(`${API_BASE}/catalogo/${effectiveSlug}`, {
      headers: this.getHeaders(effectiveSlug),
      params
    }).pipe(
      tap(info => {
        this._tiendaInfo.set(info);
        const brandingInfo: TenantPublicInfo = {
          tenantId: info.tenantId,
          nombreComercial: info.nombreComercial,
          subdominio: info.subdominio,
          logoUrl: info.logoUrl,
          moneda: info.moneda,
          colorPrimario: info.colorPrimario
        };
        this.infoTenant.set(brandingInfo);
        this.aplicarTemaVisual(brandingInfo);
        this._sucursales.set(info.sucursales || []);

        if (!this._sucursalSeleccionada() && info.sucursales.length > 0) {
          const defaultSucursal = sucursalId ?? info.sucursales[0].id;
          this._sucursalSeleccionada.set(defaultSucursal);
        }
      })
    );
  }

  /**
   * Carga o actualiza el estado de la cesta de compras vinculada al tenant y sessionToken.
   * GET /api/v1/tienda/{slug}/carrito
   */
  cargarCarrito(subdominio?: string, sucursalId?: number): Observable<Carrito> {
    this._cargandoCarrito.set(true);
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';
    const effectiveToken = this.initSessionToken(effectiveSlug);

    let params = new HttpParams().set('sessionToken', effectiveToken);
    const effectiveSucursal = sucursalId ?? this._sucursalSeleccionada();
    if (effectiveSucursal) {
      params = params.set('sucursalId', effectiveSucursal.toString());
    }

    return this.http.get<Carrito>(`${API_BASE}/${effectiveSlug}/carrito`, {
      headers: this.getHeaders(effectiveSlug),
      params
    }).pipe(
      tap({
        next: (c) => {
          this._carrito.set(c);
          this._cargandoCarrito.set(false);
        },
        error: () => this._cargandoCarrito.set(false)
      })
    );
  }

  /**
   * Añade una variante al carrito del tenant actual.
   * POST /api/v1/tienda/{slug}/carrito/items
   */
  agregarItem(varianteId: string, cantidad: number = 1, subdominio?: string): Observable<Carrito> {
    this._cargandoCarrito.set(true);
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';
    const body: AgregarItemRequest = { varianteId, cantidad };

    let params = new HttpParams();
    const effectiveSucursal = this._sucursalSeleccionada();
    if (effectiveSucursal) {
      params = params.set('sucursalId', effectiveSucursal.toString());
    }

    return this.http.post<Carrito>(`${API_BASE}/${effectiveSlug}/carrito/items`, body, {
      headers: this.getHeaders(effectiveSlug),
      params
    }).pipe(
      tap({
        next: (c) => {
          this._carrito.set(c);
          this._cargandoCarrito.set(false);
          this._drawerAbierto.set(true);
        },
        error: () => this._cargandoCarrito.set(false)
      })
    );
  }

  /**
   * Actualiza la cantidad de un ítem en la cesta.
   * PUT /api/v1/tienda/{slug}/carrito/items/{itemId}
   */
  actualizarCantidad(itemId: number, cantidad: number, subdominio?: string): Observable<Carrito> {
    this._cargandoCarrito.set(true);
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';
    const body: ActualizarCantidadRequest = { cantidad };

    let params = new HttpParams();
    const effectiveSucursal = this._sucursalSeleccionada();
    if (effectiveSucursal) {
      params = params.set('sucursalId', effectiveSucursal.toString());
    }

    return this.http.put<Carrito>(`${API_BASE}/${effectiveSlug}/carrito/items/${itemId}`, body, {
      headers: this.getHeaders(effectiveSlug),
      params
    }).pipe(
      tap({
        next: (c) => {
          this._carrito.set(c);
          this._cargandoCarrito.set(false);
        },
        error: () => this._cargandoCarrito.set(false)
      })
    );
  }

  /**
   * Elimina un ítem específico de la cesta.
   * DELETE /api/v1/tienda/{slug}/carrito/items/{itemId}
   */
  eliminarItem(itemId: number, subdominio?: string): Observable<Carrito> {
    this._cargandoCarrito.set(true);
    const effectiveSlug = subdominio || this.tenantSlug() || 'acmecorp';

    let params = new HttpParams();
    const effectiveSucursal = this._sucursalSeleccionada();
    if (effectiveSucursal) {
      params = params.set('sucursalId', effectiveSucursal.toString());
    }

    return this.http.delete<Carrito>(`${API_BASE}/${effectiveSlug}/carrito/items/${itemId}`, {
      headers: this.getHeaders(effectiveSlug),
      params
    }).pipe(
      tap({
        next: (c) => {
          this._carrito.set(c);
          this._cargandoCarrito.set(false);
        },
        error: () => this._cargandoCarrito.set(false)
      })
    );
  }

  /**
   * Envía el formulario de checkout para reservar inventario y crear la orden en el tenant.
   * POST /api/v1/tienda/{slug}/checkout
   */
  procesarCheckout(request: CheckoutRequest): Observable<CheckoutResponse> {
    const effectiveSlug = request.subdominio || this.tenantSlug() || 'acmecorp';
    const payload = {
      ...request,
      subdominio: effectiveSlug,
      sessionToken: this.initSessionToken(effectiveSlug)
    };

    return this.http.post<CheckoutResponse>(`${API_BASE}/${effectiveSlug}/checkout`, payload, {
      headers: this.getHeaders(effectiveSlug)
    }).pipe(
      tap(() => {
        // Al reservar exitosamente, el backend vacía el carrito
        this._carrito.set({
          id: null,
          sessionToken: this.initSessionToken(effectiveSlug),
          items: [],
          subtotal: 0,
          totalItems: 0
        });
      })
    );
  }

  /**
   * Simula la aprobación inmediata del pago de una reserva en curso.
   * POST /api/v1/tienda/{slug}/checkout/{pedidoId}/simular-pago
   */
  simularPago(pedidoId: string, slug?: string): Observable<CheckoutResponse> {
    const effectiveSlug = slug || this.tenantSlug() || 'acmecorp';
    return this.http.post<CheckoutResponse>(`${API_BASE}/${effectiveSlug}/checkout/${pedidoId}/simular-pago`, {}, {
      headers: this.getHeaders(effectiveSlug)
    });
  }

  /**
   * Consulta pública de rastreo y despacho de una orden.
   * GET /api/v1/tienda/{slug}/rastreo?numeroPedido={codigo}&email={opcional}
   */
  obtenerRastreo(slug: string, numeroPedido: string, email?: string): Observable<RastreoPedidoPublico> {
    const effectiveSlug = slug ? slug.trim().toLowerCase() : 'acmecorp';
    let params = new HttpParams().set('numeroPedido', numeroPedido.trim());
    if (email && email.trim()) {
      params = params.set('email', email.trim());
    }

    return this.http.get<RastreoPedidoPublico>(`${API_BASE}/${effectiveSlug}/rastreo`, {
      params
    });
  }
}
