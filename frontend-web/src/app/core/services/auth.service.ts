import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router, NavigationEnd } from '@angular/router';
import { Observable, tap, filter } from 'rxjs';
import { AuthResponse, LoginRequest, UserSession, VerificacionEmailResponse } from '../models/auth.models';
import { TenantBrandingService } from './tenant-branding.service';
import { PermisoCampoService } from './permiso-campo.service';

const API_URL = 'http://localhost:8080/api/v1/auth';
const TOKEN_KEY = 'auth_token';
const SESSION_KEY = 'user_session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly tenantBrandingService = inject(TenantBrandingService);
  private readonly permisoCampoService = inject(PermisoCampoService);

  // ──────────────────────────────────────────
  // Estado reactivo mediante Angular Signals
  // ──────────────────────────────────────────
  private readonly _currentUser = signal<UserSession | null>(null);
  private readonly _token = signal<string | null>(null);

  /** Sesión del usuario actualmente autenticado */
  readonly currentUser = this._currentUser.asReadonly();

  /** true si hay una sesión activa */
  readonly isAuthenticated = computed(() => this._currentUser() !== null);

  /** tenantId del usuario activo (null para SUPER_ADMIN) */
  readonly currentTenant = computed(() => this._currentUser()?.tenantId ?? null);

  constructor() {
    // Restaura la sesión desde localStorage al iniciar la app
    this._restoreSession();

    // Si no hay usuario autenticado, restablecer tema por defecto
    if (!this._currentUser()) {
      this.tenantBrandingService.resetearTemaPorDefecto();
    }

    // Al navegar a /login o si no hay sesión activa, asegurar tema limpio por defecto
    this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe((event) => {
        const url = event.urlAfterRedirects || event.url;
        if (url.startsWith('/login') || url === '/' || !this._currentUser()) {
          this.tenantBrandingService.resetearTemaPorDefecto();
        }
      });
  }

  // ──────────────────────────────────────────
  // Métodos públicos
  // ──────────────────────────────────────────

  /**
   * Autentica al usuario contra el backend.
   * Almacena el token y actualiza el estado de sesión.
   */
  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API_URL}/login`, credentials)
      .pipe(tap((response) => this._handleAuthSuccess(response)));
  }

  /**
   * Cierra la sesión: limpia storage, reinicia Signals, resetea tema y redirige a /login.
   */
  logout(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(SESSION_KEY);
    this._token.set(null);
    this._currentUser.set(null);
    this.tenantBrandingService.resetearTemaPorDefecto();
    this.router.navigate(['/login']);
  }

  /**
   * Devuelve el JWT almacenado o null si no hay sesión.
   */
  getToken(): string | null {
    return this._token();
  }

  /**
   * Verifica si el usuario tiene el rol indicado.
   */
  hasRole(role: string): boolean {
    return this._currentUser()?.rol === role;
  }

  /**
   * Actualiza los datos de perfil del usuario en la sesión activa y en localStorage.
   */
  updateSessionProfile(datos: { nombreCompleto?: string | null; avatarUrl?: string | null }): void {
    const current = this._currentUser();
    if (!current) return;
    const updated: UserSession = {
      ...current,
      ...(datos.nombreCompleto !== undefined ? { nombreCompleto: datos.nombreCompleto } : {}),
      ...(datos.avatarUrl !== undefined ? { avatarUrl: datos.avatarUrl } : {}),
    };
    this._currentUser.set(updated);
    try {
      localStorage.setItem(SESSION_KEY, JSON.stringify(updated));
    } catch {
      // Ignorar excepciones de localStorage
    }
  }

  // ──────────────────────────────────────────
  // Métodos privados
  // ──────────────────────────────────────────

  private _handleAuthSuccess(response: AuthResponse): void {
    localStorage.setItem(TOKEN_KEY, response.token);
    const sessionData: UserSession = {
      email: response.email,
      rol: response.rol,
      tenantId: response.tenantId,
      nombreTenant: response.nombreTenant,
      nombreCompleto: response.nombreCompleto ?? null,
      avatarUrl: response.avatarUrl ?? null,
      permisos: response.permisos || [],
    };
    localStorage.setItem(
      SESSION_KEY,
      JSON.stringify({
        email: response.email,
        rol: response.rol,
        tenantId: response.tenantId,
        nombreTenant: response.nombreTenant,
        nombreCompleto: response.nombreCompleto ?? null,
        avatarUrl: response.avatarUrl ?? null,
        permisos: response.permisos || [],
      })
    );
    this._token.set(response.token);
    this._currentUser.set(sessionData);

    if (response.rol === 'ROLE_SUPER_ADMIN' || !response.tenantId) {
      this.tenantBrandingService.resetearTemaPorDefecto();
    }

    this.permisoCampoService.cargarMisPermisos().subscribe();
  }

  private _restoreSession(): void {
    const storedToken = localStorage.getItem(TOKEN_KEY);
    const savedUserStr = localStorage.getItem(SESSION_KEY);
    if (storedToken && savedUserStr) {
      try {
        const savedUser = JSON.parse(savedUserStr);
        this._token.set(storedToken);
        this._currentUser.set({
          ...savedUser,
          permisos: savedUser.permisos || [],
        });
      } catch {
        this.logout();
      }
    }
  }

  /**
   * Verifica la dirección de correo electrónico mediante el token público.
   */
  verificarEmail(token: string): Observable<VerificacionEmailResponse> {
    return this.http.get<VerificacionEmailResponse>('http://localhost:8080/api/v1/public/auth/verify-email', {
      params: { token }
    });
  }

  /**
   * Solicita el reenvío de un enlace de verificación de correo vía Mailtrap.
   */
  reenviarVerificacion(email: string): Observable<VerificacionEmailResponse> {
    return this.http.post<VerificacionEmailResponse>('http://localhost:8080/api/v1/public/auth/resend-verification', {
      email
    });
  }
}
