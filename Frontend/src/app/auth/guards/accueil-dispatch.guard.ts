import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';

/**
 * Guard dispatcher pour l'accueil : redirige chaque utilisateur vers
 * la page d'accueil correspondant à son département.
 *
 * - SYSTEM_ADMIN ou Finance → /portail/accueil/finance
 * - Marchés                 → /portail/accueil/marches  (GBAN-86)
 * - Autre département       → /portail/accueil/bienvenue  (placeholder)
 *
 * Pour ajouter l'accueil d'un autre département : ajouter un `if` avant le fallback bienvenue.
 */
export const accueilDispatchGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router      = inject(Router);

  if (!authService.isAuthenticated()) {
    router.navigate(['/login'], { queryParams: { returnUrl: state.url } });
    return false;
  }

  if (authService.isSystemAdmin() || authService.belongsToDepartment('Finance')) {
    return router.createUrlTree(['/portail/accueil/finance']);
  }

  if (authService.belongsToDepartment('MARCHES')) {
    return router.createUrlTree(['/portail/accueil/marches']);
  }

  // Placeholder — remplacer par une redirection spécifique
  // quand l'accueil d'un autre département sera construit.
  return router.createUrlTree(['/portail/accueil/bienvenue']);
};
