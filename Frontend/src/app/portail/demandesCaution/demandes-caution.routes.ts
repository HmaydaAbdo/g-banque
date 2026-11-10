import { Routes } from '@angular/router';

export const DEMANDES_CAUTION_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./views/demandes-caution-dashboard/demandes-caution-dashboard.component')
      .then(m => m.DemandesCautionDashboardComponent),
  },
  {
    path: 'imprimer/:id',
    loadComponent: () => import('./views/demande-caution-print/demande-caution-print.component')
      .then(m => m.DemandeCautionPrintComponent),
  },
  {
    path: 'nouvelle',
    loadComponent: () => import('./views/demande-caution-form/demande-caution-form.component')
      .then(m => m.DemandeCautionFormComponent),
  },
  {
    path: 'modeles-standards',
    loadComponent: () => import('./views/modeles-standards/modeles-standards.component')
      .then(m => m.ModelesStandardsComponent),
  },
];
