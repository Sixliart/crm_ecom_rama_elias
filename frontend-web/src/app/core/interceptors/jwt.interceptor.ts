import { inject } from '@angular/core';
import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Interceptor funcional JWT (Angular 18 standalone).
 *
 * Responsabilidades:
 *  1. Inyecta el header `Authorization: Bearer <token>` en cada petición
 *     saliente cuando existe una sesión activa.
 *  2. Inyecta el header `X-Tenant-Id` si el usuario tiene un tenantId activo.
 *  3. Captura errores HTTP 401 (token expirado / inválido) y ejecuta logout.
 */
export const jwtInterceptor: HttpInterceptorFn = (req, next) => {
  // 1. Si la petición ya trae una cabecera Authorization explícita (ej. sesión de cliente en tienda pública), no sobrescribir
  if (req.headers.has('Authorization')) {
    return next(req);
  }

  // 2. Las rutas de cliente y tienda pública no deben heredar el token del panel administrativo
  const isPublicOrClientUrl = req.url.includes('/api/cliente') ||
                              req.url.includes('/api/v1/cliente') ||
                              req.url.includes('/api/public') ||
                              req.url.includes('/api/v1/tienda');
  if (isPublicOrClientUrl) {
    return next(req);
  }

  const authService = inject(AuthService);
  const token = authService.getToken();
  const tenantId = authService.currentTenant();

  let headers = req.headers;

  if (token) {
    headers = headers.set('Authorization', `Bearer ${token}`);
    if (tenantId) {
      headers = headers.set('X-Tenant-Id', tenantId);
    }
  }

  const sessionToken = localStorage.getItem('session_token');
  if (sessionToken && !headers.has('X-Session-Token')) {
    headers = headers.set('X-Session-Token', sessionToken);
  }

  const authReq = req.clone({ headers });

  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        authService.logout();
      }
      return throwError(() => error);
    })
  );
};
