import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Guardia funcional que restringe el acceso exclusivamente a usuarios con rol ROLE_SUPER_ADMIN.
 * Si intenta acceder cualquier otro usuario, redirige a /admin/dashboard.
 */
export const superAdminGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.currentUser()?.rol === 'ROLE_SUPER_ADMIN') {
    return true;
  }

  return router.createUrlTree(['/admin/dashboard']);
};
