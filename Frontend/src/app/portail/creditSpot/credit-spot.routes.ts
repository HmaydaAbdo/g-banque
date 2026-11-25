import { Routes } from '@angular/router';

export const CREDIT_SPOT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./views/credit-spot-list/credit-spot-list.component').then(m => m.CreditSpotListComponent)
  },
  {
    path: 'new',
    loadComponent: () => import('./views/credit-spot-form/credit-spot-form.component').then(m => m.CreditSpotFormComponent)
  },
  {
    path: 'edit/:id',
    loadComponent: () => import('./views/credit-spot-form/credit-spot-form.component').then(m => m.CreditSpotFormComponent)
  },
  {
    path: 'encours/:id',
    loadComponent: () => import('./views/credit-spot-encours/credit-spot-encours.component').then(m => m.CreditSpotEncoursComponent)
  },
  {
    path: 'deblocages',
    loadComponent: () => import('./views/deblocage-list/deblocage-list.component').then(m => m.DeblocageListComponent)
  },
  {
    path: 'deblocages/new',
    loadComponent: () => import('./views/deblocage-form/deblocage-form.component').then(m => m.DeblocageFormComponent)
  },
  {
    path: 'deblocages/edit/:id',
    loadComponent: () => import('./views/deblocage-form/deblocage-form.component').then(m => m.DeblocageFormComponent)
  },
  {
    path: 'remboursements',
    loadComponent: () => import('./views/remboursement-list/remboursement-list.component').then(m => m.RemboursementListComponent)
  },
  {
    path: 'remboursements/new',
    loadComponent: () => import('./views/remboursement-form/remboursement-form.component').then(m => m.RemboursementFormComponent)
  },
  {
    path: 'remboursements/edit/:id',
    loadComponent: () => import('./views/remboursement-form/remboursement-form.component').then(m => m.RemboursementFormComponent)
  }
];
