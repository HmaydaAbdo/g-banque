import { Component } from '@angular/core';
import { IndicateursDemandesCautionComponent } from '../../../demandesCaution/components/indicateurs-demandes-caution/indicateurs-demandes-caution.component';

/** Tableau de bord du département Marchés (GBAN-86) : suivi des demandes de caution par état. */
@Component({
  selector: 'app-accueil-marches',
  standalone: true,
  imports: [IndicateursDemandesCautionComponent],
  template: `
    <main class="page">
      <header>
        <h1>Tableau de bord</h1>
        <p>Suivi des demandes de caution du département Marchés.</p>
      </header>
      <app-indicateurs-demandes-caution/>
    </main>`,
  styles: [`:host{display:block;height:100%;overflow:auto;background:var(--color-page-bg)}.page{max-width:1440px;margin:auto;padding:var(--space-4,1rem) var(--space-5,1.25rem) var(--space-12,3rem);display:grid;gap:var(--space-4,1rem)}header h1{margin:0 0 2px;font-size:var(--text-xl);font-weight:var(--weight-bold);color:var(--color-text-primary)}header p{margin:0;color:var(--color-text-secondary)}`],
})
export class AccueilMarchesComponent {}
