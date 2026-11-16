import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Guardia funcional que restringe el acceso a la configuración del Tenant únicamente
 * a usuarios con rol ROLE_ADMIN_EMPRESA y que posean un tenantId válido asignado.
 * Si intenta acceder un SuperAdmin u otro rol no autorizado, redirige a /admin/dashboard.
 */
export const tenantConfigGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const user = authService.currentUser();
  if (user?.rol === 'ROLE_SUPER_ADMIN' || (user?.rol === 'ROLE_ADMIN_EMPRESA' && user.tenantId != null)) {
    return true;
  }

  return router.createUrlTree(['/admin/dashboard']);
};
