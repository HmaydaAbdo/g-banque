import { Routes } from '@angular/router';
import { departmentGuard } from '../../../auth/guards/department.guard';
import { systemAdminGuard } from '../../../auth/guards/system-admin.guard';

/**
 * Routes du module Caution.
 *
 * Structure :
 *   /portail/cautions                → liste des cautions
 *   /portail/cautions/new            → création
 *   /portail/cautions/edit/:id       → modification
 *   /portail/cautions/commissions    → liste des commissions sur cautions
 *   /portail/cautions/tva            → liste des TVA sur cautions
 *   /portail/cautions/parametres     → paramètres du domaine Caution (délai avant ouverture, copies du courrier)
 *
 * Accès : liste, création et modification partagées Finance / Marchés (membre ou directeur) ;
 * commissions et TVA réservées à Finance ; paramètres visibles de Finance et Marchés, modifiables par SYSTEM_ADMIN
 * seul (conditionné dans l'UI) ; SYSTEM_ADMIN partout (cf. docs/rbac/README.md, chapitre Caution).
 * La suppression définitive (SYSTEM_ADMIN uniquement) est conditionnée dans l'UI
 * (isSystemAdmin()), pas par un guard de route dédié.
 */
export const CAUTION_ROUTES: Routes = [
  {
    path: 'commissions/rattrapage',
    canActivate: [systemAdminGuard],
    loadComponent: () => import('../views/commission-caution-rattrapage/commission-caution-rattrapage.component')
      .then(m => m.CommissionCautionRattrapageComponent),
  },
  {
    path: '',
    canActivate: [departmentGuard(['Finance', 'MARCHES'])],
    loadComponent: () =>
      import('../views/caution-list/caution-list.component')
        .then(m => m.CautionListComponent),
  },
  {
    path: 'new',
    canActivate: [departmentGuard(['Finance', 'MARCHES'])],
    loadComponent: () =>
      import('../views/caution-form/caution-form.component')
        .then(m => m.CautionFormComponent),
  },
  {
    path: 'edit/:id',
    canActivate: [departmentGuard(['Finance', 'MARCHES'])],
    loadComponent: () =>
      import('../views/caution-form/caution-form.component')
        .then(m => m.CautionFormComponent),
  },
  {
    path: 'commissions',
    canActivate: [departmentGuard('Finance')],
    loadComponent: () =>
      import('../views/commission-caution-list/commission-caution-list.component')
        .then(m => m.CommissionCautionListComponent),
  },
  {
    path: 'commissions/edit/:id',
    canActivate: [departmentGuard('Finance')],
    loadComponent: () =>
      import('../views/commission-caution-form/commission-caution-form.component')
        .then(m => m.CommissionCautionFormComponent),
  },
  {
    path: 'tva',
    canActivate: [departmentGuard('Finance')],
    loadComponent: () =>
      import('../views/tva-caution-list/tva-caution-list.component')
        .then(m => m.TvaCautionListComponent),
  },
  {
    path: 'parametres',
    canActivate: [departmentGuard(['Finance', 'MARCHES'])],
    loadComponent: () =>
      import('../views/parametres-caution/parametres-caution.component')
        .then(m => m.ParametresCautionComponent),
  },
];
