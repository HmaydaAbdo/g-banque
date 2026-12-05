import { Routes } from '@angular/router';

/**
 * Routes des demandes de caution et des modèles standards (module Caution partagé Finance / Marchés,
 * guard posé sur la route parente dans portail.routes.ts).
 *
 * Circuit sans papier (GBAN-76 à GBAN-78) : la liste porte la frise du circuit, l'impression et le courrier à la banque ;
 * `a-valider` est l'écran de décision de la DT et de la DAF (`?direction=dt|daf&ids=…`).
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
    path: 'a-valider',
    loadComponent: () => import('./views/a-valider/a-valider.component')
      .then(m => m.AValiderComponent),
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
