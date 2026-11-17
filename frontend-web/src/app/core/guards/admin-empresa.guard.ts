import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Guardia funcional que restringe el acceso a usuarios con rol
 * ROLE_ADMIN_EMPRESA o ROLE_SUPER_ADMIN.
 * En caso de no contar con el rol adecuado, redirige a /admin/dashboard.
 */
export const adminEmpresaGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const rol = authService.currentUser()?.rol;
  if (rol === 'ROLE_ADMIN_EMPRESA' || rol === 'ROLE_SUPER_ADMIN') {
    return true;
  }

  return router.createUrlTree(['/admin/dashboard']);
};
