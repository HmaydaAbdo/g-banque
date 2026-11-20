import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';
import { DepartmentRoleType } from '../types/DepartmentRoleType';

/**
 * Factory de guard pour une route réservée à un ou plusieurs départements.
 *
 * - Sans `minRole` : accessible à tout membre (MEMBER ou DIRECTOR) d'au moins un des départements.
 * - Avec `minRole` : réservé à ce rôle précis dans au moins un des départements.
 * - SYSTEM_ADMIN passe toujours (accès transversal).
 *
 * Vérifie qu'une session est ouverte avant le contrôle d'autorité.
 *
 * Usage : `canActivate: [departmentGuard('TRESORERIE')]`,
 * `canActivate: [departmentGuard('TRESORERIE', 'DIRECTOR')]` ou
 * `canActivate: [departmentGuard(['Finance', 'MARCHES'])]` (module partagé).
 */
export function departmentGuard(department: string | string[], minRole?: DepartmentRoleType): CanActivateFn {
  const departments = Array.isArray(department) ? department : [department];
  return (route, state) => {
    const authService = inject(AuthService);
    const router = inject(Router);

    if (!authService.isAuthenticated()) {
      router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
      return false;
    }

    if (authService.isSystemAdmin()) {
      return true;
    }

    const hasAccess = departments.some(dept => minRole
      ? authService.hasDepartmentRole(dept, minRole)
      : authService.belongsToDepartment(dept));

    if (!hasAccess) {
      router.navigate(['/portail/unauthorized']);
    }
    return hasAccess;
  };
}
