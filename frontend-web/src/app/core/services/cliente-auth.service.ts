import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import {
  ClienteAuthResponse,
  ClientePerfil,
  ClienteActualizarPerfilRequest,
  ClientePedidoResumen,
  ClientePedidoDetalle,
  LoginClienteRequest,
  RegistroClienteRequest,
  PageResponse
} from '../models/cliente.models';
import { TicketSoporte } from '../models/soporte.models';
import { API_BASE_V1 } from '../util';

const API_BASE = API_BASE_V1;

@Injectable({
  providedIn: 'root'
})
export class ClienteAuthService {
  private readonly http = inject(HttpClient);

  // Slug de la tienda activa en el contexto
  readonly currentSlug = signal<string>('acmecorp');

  // Estado del cliente logueado
  private readonly _currentCliente = signal<ClientePerfil | null>(null);
  readonly currentCliente = this._currentCliente.asReadonly();

  // Token JWT del cliente para la tienda actual
  private readonly _token = signal<string | null>(null);
  readonly token = this._token.asReadonly();

  // ¿Está autenticado el cliente en la tienda activa?
  readonly isAuthenticated = computed(() => this._token() !== null && this._currentCliente() !== null);

  // Cargando indicador
  readonly cargando = signal<boolean>(false);

  constructor() {
    this.restaurarSesion('acmecorp');
  }

  /**
   * Cambia el slug activo y restaura la sesión de cliente correspondiente a ESA tienda.
   * La sesión no se comparte entre distintas tiendas (ej. /tienda/acmecorp vs /tienda/dismac).
   */
  setSlug(slug: string): void {
    const clean = slug ? slug.trim().toLowerCase() : 'acmecorp';
    this.currentSlug.set(clean);
    this.restaurarSesion(clean);
  }

  private restaurarSesion(slug: string): void {
    if (typeof localStorage === 'undefined') return;
    try {
      const token = localStorage.getItem(`cliente_token_${slug}`);
      const userStr = localStorage.getItem(`cliente_user_${slug}`);
      if (token && userStr) {
        this._token.set(token);
        this._currentCliente.set(JSON.parse(userStr));
      } else {
        this._token.set(null);
        this._currentCliente.set(null);
      }
    } catch {
      this._token.set(null);
      this._currentCliente.set(null);
    }
  }

  private guardarSesion(slug: string, resp: ClienteAuthResponse): void {
    if (typeof localStorage === 'undefined') return;
    try {
      localStorage.setItem(`cliente_token_${slug}`, resp.token);
      const perfil: ClientePerfil = {
        id: resp.id,
        nombre: resp.nombre,
        email: resp.email,
        telefono: resp.telefono,
        direccion: resp.direccion
      };
      localStorage.setItem(`cliente_user_${slug}`, JSON.stringify(perfil));
      this._token.set(resp.token);
      this._currentCliente.set(perfil);
    } catch (e) {
      console.error('Error guardando sesión de cliente', e);
    }
  }

  /**
   * Registra una nueva cuenta de cliente en la tienda activa.
   */
  registro(slug: string, req: RegistroClienteRequest): Observable<ClienteAuthResponse> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    this.cargando.set(true);

    return this.http.post<ClienteAuthResponse>(`${API_BASE}/public/tiendas/${cleanSlug}/clientes/registro`, req).pipe(
      tap({
        next: (resp) => {
          if (resp.token && resp.emailVerificado !== false) {
            this.guardarSesion(cleanSlug, resp);
          }
          this.cargando.set(false);
        },
        error: () => this.cargando.set(false)
      })
    );
  }

  /**
   * Reenvía el correo de verificación para una cuenta de cliente en la tienda.
   */
  reenviarVerificacion(slug: string, email: string): Observable<any> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.post(`${API_BASE}/public/tiendas/${cleanSlug}/clientes/resend-verification`, { email });
  }

  /**
   * Inicia sesión con la cuenta de cliente en la tienda activa.
   */
  login(slug: string, req: LoginClienteRequest): Observable<ClienteAuthResponse> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    this.cargando.set(true);

    return this.http.post<ClienteAuthResponse>(`${API_BASE}/public/tiendas/${cleanSlug}/clientes/login`, req).pipe(
      tap({
        next: (resp) => {
          this.guardarSesion(cleanSlug, resp);
          this.cargando.set(false);
        },
        error: () => this.cargando.set(false)
      })
    );
  }

  /**
   * Cierra la sesión del cliente en la tienda activa.
   */
  logout(slug?: string): void {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(`cliente_token_${cleanSlug}`);
      localStorage.removeItem(`cliente_user_${cleanSlug}`);
    }
    this._token.set(null);
    this._currentCliente.set(null);
  }

  private getAuthHeaders(slug?: string): HttpHeaders {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    let token = this._token();
    if (!token && typeof localStorage !== 'undefined') {
      token = localStorage.getItem(`cliente_token_${cleanSlug}`)
        || localStorage.getItem(`cliente_token_${cleanSlug.toLowerCase()}`);
      if (token) {
        this._token.set(token);
      }
    }

    let headers = new HttpHeaders();
    if (token) {
      headers = headers.set('Authorization', `Bearer ${token}`);
    }
    return headers;
  }

  /**
   * Obtiene los datos del perfil del cliente autenticado.
   */
  obtenerPerfil(slug?: string): Observable<ClientePerfil> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.get<ClientePerfil>(`${API_BASE}/cliente/me`, {
      headers: this.getAuthHeaders(cleanSlug)
    }).pipe(
      tap(perfil => {
        this._currentCliente.set(perfil);
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem(`cliente_user_${cleanSlug}`, JSON.stringify(perfil));
        }
      })
    );
  }

  /**
   * Actualiza los datos del cliente autenticado.
   */
  actualizarPerfil(req: ClienteActualizarPerfilRequest, slug?: string): Observable<ClientePerfil> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.put<ClientePerfil>(`${API_BASE}/cliente/me`, req, {
      headers: this.getAuthHeaders(cleanSlug)
    }).pipe(
      tap(perfil => {
        this._currentCliente.set(perfil);
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem(`cliente_user_${cleanSlug}`, JSON.stringify(perfil));
        }
      })
    );
  }

  /**
   * Lista los pedidos del cliente con filtro opcional por estado y paginación.
   */
  listarPedidos(estado?: string, page: number = 0, size: number = 10, slug?: string): Observable<PageResponse<ClientePedidoResumen>> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (estado && estado !== 'TODOS') {
      params = params.set('estado', estado);
    }

    return this.http.get<PageResponse<ClientePedidoResumen>>(`${API_BASE}/cliente/pedidos`, {
      headers: this.getAuthHeaders(cleanSlug),
      params
    });
  }

  /**
   * Obtiene el detalle completo de un pedido con su línea de tiempo.
   */
  obtenerDetallePedido(pedidoId: string, slug?: string): Observable<ClientePedidoDetalle> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.get<ClientePedidoDetalle>(`${API_BASE}/cliente/pedidos/${pedidoId}`, {
      headers: this.getAuthHeaders(cleanSlug)
    });
  }

  /**
   * Obtiene el historial de tickets de soporte e incidencias levantados por el cliente autenticado.
   */
  listarTickets(slug?: string): Observable<TicketSoporte[]> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.get<TicketSoporte[]>(`${API_BASE}/cliente/tickets`, {
      headers: this.getAuthHeaders(cleanSlug)
    });
  }

  /**
   * Registra un nuevo reclamo o ticket de soporte para el cliente autenticado.
   */
  crearTicket(req: any, slug?: string): Observable<TicketSoporte> {
    const cleanSlug = slug ? slug.trim().toLowerCase() : this.currentSlug();
    return this.http.post<TicketSoporte>(`${API_BASE}/cliente/tickets`, req, {
      headers: this.getAuthHeaders(cleanSlug)
    });
  }
}

