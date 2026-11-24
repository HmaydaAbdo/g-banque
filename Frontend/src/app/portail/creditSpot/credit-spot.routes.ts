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
  }
];
