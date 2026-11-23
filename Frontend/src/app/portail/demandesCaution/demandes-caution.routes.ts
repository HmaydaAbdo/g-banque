import { Routes } from '@angular/router';

/**
 * Routes des demandes de caution et des modèles standards (module Caution partagé Finance / Marchés,
 * guard posé sur la route parente dans portail.routes.ts).
 *
 * Circuit après l'enregistrement : `dossier/:id` (document de signature, scans, courriers), `dossier/:id/imprimer`,
 * `dossier/:id/banques` (assistant de saisie des banques retenues par la DAF).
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
    path: 'dossier/:id',
    loadComponent: () => import('./views/dossier-detail/dossier-detail.component')
      .then(m => m.DossierDetailComponent),
  },
  {
    path: 'dossier/:id/imprimer',
    loadComponent: () => import('./views/dossier-print/dossier-print.component')
      .then(m => m.DossierPrintComponent),
  },
  {
    path: 'dossier/:id/banques',
    loadComponent: () => import('./views/dossier-banques/dossier-banques.component')
      .then(m => m.DossierBanquesComponent),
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
