import { inject } from '@angular/core';
import { CanActivateFn, Router, ActivatedRouteSnapshot } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Guardia funcional que verifica permisos granulares.
 * 
 * Uso en routes:
 * {
 *   path: 'auditoria',
 *   canActivate: [permisoGuard('audit.view')],
 *   ...
 * }
 */
export function permisoGuard(permisoRequerido: string): CanActivateFn {
  return (route: ActivatedRouteSnapshot) => {
    const authService = inject(AuthService);
    const router = inject(Router);

    const currentUser = authService.currentUser();
    // SuperAdmin tiene acceso global a todos los módulos sin restricción por permiso modular
    if (currentUser?.rol === 'ROLE_SUPER_ADMIN') {
      return true;
    }

    const userPermisos = currentUser?.permisos || [];
    
    // Si el usuario tiene el permiso requerido, permitir acceso
    if (userPermisos.includes(permisoRequerido)) {
      return true;
    }

    // Si no tiene el permiso, redirigir al dashboard
    return router.createUrlTree(['/admin/dashboard']);
  };
}
