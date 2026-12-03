import { Routes } from '@angular/router';

/**
 * Routes des demandes de caution et des modèles standards (module Caution partagé Finance / Marchés,
 * guard posé sur la route parente dans portail.routes.ts).
 *
 * Circuit sans papier (GBAN-76, GBAN-77) : la liste porte l'impression, la validation et le refus DT, le refus DAF et le
 * courrier à la banque ; `validation-daf?ids=…` est la page où la Direction financière choisit les banques et valide.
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
    path: 'validation-daf',
    loadComponent: () => import('./views/validation-daf/validation-daf.component')
      .then(m => m.ValidationDafComponent),
  },
  {
    // La liste des modèles standards est l'onglet « Modèles standards » de « Les Cautions › Paramètres » (GBAN-83).
    path: 'modeles-standards',
    pathMatch: 'full',
    redirectTo: '/portail/cautions/parametres?onglet=modeles',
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
