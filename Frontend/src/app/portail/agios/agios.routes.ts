import { Routes } from '@angular/router';

export const AGIOS_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./views/agios-list/agios-list.component').then(m => m.AgiosListComponent)
  },
  {
    path: 'new',
    loadComponent: () => import('./views/agios-form/agios.form.component').then(m => m.AgiosFormComponent)
  },
  {
    path: 'edit/:id',
    loadComponent: () => import('./views/agios-form/agios.form.component').then(m => m.AgiosFormComponent)
  },
  {
    path: ':id/journalier',
    loadComponent: () => import('./views/agios-journalier/agios-journalier.component').then(m => m.AgiosJournalierComponent)
  }
];
