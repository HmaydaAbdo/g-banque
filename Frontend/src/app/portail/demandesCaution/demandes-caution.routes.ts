import { Routes } from '@angular/router';

/**
 * Routes des demandes de caution et des modèles standards (module Caution partagé Finance / Marchés,
 * guard posé sur la route parente dans portail.routes.ts).
 */
export const DEMANDES_CAUTION_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./views/demandes-caution-dashboard/demandes-caution-dashboard.component')
      .then(m => m.DemandesCautionDashboardComponent),
  },
  {
    path: 'nouvelle',
    loadComponent: () => import('./views/demande-caution-form/demande-caution-form.component')
      .then(m => m.DemandeCautionFormComponent),
  },
  {
    path: 'import',
    loadComponent: () => import('./views/demande-caution-import/demande-caution-import.component')
      .then(m => m.DemandeCautionImportComponent),
  },
  {
    path: 'modifier/:id',
    loadComponent: () => import('./views/demande-caution-form/demande-caution-form.component')
      .then(m => m.DemandeCautionFormComponent),
  },
  {
    path: 'imprimer/:id',
    loadComponent: () => import('./views/demande-caution-print/demande-caution-print.component')
      .then(m => m.DemandeCautionPrintComponent),
  },
  {
    path: 'imprimer-lot',
    loadComponent: () => import('./views/demandes-caution-print-lot/demandes-caution-print-lot.component')
      .then(m => m.DemandesCautionPrintLotComponent),
  },
  {
    path: 'modeles-standards',
    loadComponent: () => import('./views/modeles-standards-list/modeles-standards-list.component')
      .then(m => m.ModelesStandardsListComponent),
  },
  {
    path: 'modeles-standards/nouveau',
    loadComponent: () => import('./views/modele-standard-form/modele-standard-form.component')
      .then(m => m.ModeleStandardFormComponent),
  },
  {
    path: 'modeles-standards/modifier/:id',
    loadComponent: () => import('./views/modele-standard-form/modele-standard-form.component')
      .then(m => m.ModeleStandardFormComponent),
  },
];
