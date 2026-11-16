import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Guardia funcional de autenticación (Angular 18 standalone).
 *
 * Permite el acceso a rutas protegidas únicamente si el usuario
 * tiene una sesión activa. En caso contrario, redirige a /login.
 */
export const authGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    const rol = authService.currentUser()?.rol;
    if (rol === 'ROLE_CLIENTE') {
      return router.createUrlTree(['/login']);
    }
    return true;
  }

  return router.createUrlTree(['/login']);
};
