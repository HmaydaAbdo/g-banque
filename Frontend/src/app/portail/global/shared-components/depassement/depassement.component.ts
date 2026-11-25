import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { DecimalPipe } from '@angular/common';

/**
 * Avertissement « Dépassement » (GBAN-40) : part des remboursements qui dépasse les déblocages. Calculé à l'affichage
 * par le backend, jamais stocké ; ne s'affiche que pour un montant > 0.
 * `prevu` : remboursement pas encore payé — le dépassement que sa validation provoquerait.
 */
@Component({
  selector: 'app-depassement',
  standalone: true,
  imports: [DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (montant && montant > 0) {
      <span class="depassement" role="status">
        <i class="pi pi-exclamation-triangle" aria-hidden="true"></i>
        {{ prevu ? 'Dépassement prévu' : 'Dépassement' }} : {{ montant | number:'1.2-2' }} DH
      </span>
    }
  `,
  styles: [`
    .depassement {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      font-size: 0.8125rem;
      font-weight: 500;
      color: var(--color-warning-text);
      white-space: nowrap;
      font-variant-numeric: tabular-nums;
    }
  `],
})
export class DepassementComponent {
  @Input() montant: number | null | undefined;
  @Input() prevu = false;
}
