import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { LIBELLES_STATUT, STATUTS_DU_CIRCUIT, StatutDemande } from '../../dtos/circuit-demande.dto';

/** Filtre choisi dans la frise : un état du circuit, ou '' pour toutes les demandes. */
export type FiltreStatut = '' | StatutDemande;

/**
 * Frise horizontale du circuit sans papier (GBAN-78) : une étape par état, avec le nombre de demandes ; un clic filtre la
 * liste. Elle remplace la liste déroulante « État ». Les nombres sont fournis par la page (null tant qu'inconnus).
 */
@Component({
  selector: 'app-frise-circuit',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav class="frise" aria-label="Étapes du circuit">
      <button type="button" class="etape toutes" [attr.aria-pressed]="actif() === ''" (click)="choisir.emit('')">
        <span class="libelle">Toutes</span><span class="n">{{ total() ?? '–' }}</span>
      </button>
      <span class="separateur" aria-hidden="true"></span>
      <button type="button" class="etape attente" [attr.aria-pressed]="actif() === 'A_VALIDER_DT'" (click)="choisir.emit('A_VALIDER_DT')">
        <span class="rang" aria-hidden="true">1</span><span class="libelle">{{ libelles.A_VALIDER_DT }}</span><span class="n">{{ nombre('A_VALIDER_DT') }}</span>
      </button>
      <i class="pi pi-angle-right fleche" aria-hidden="true"></i>
      <button type="button" class="etape attente" [attr.aria-pressed]="actif() === 'A_VALIDER_DAF'" (click)="choisir.emit('A_VALIDER_DAF')">
        <span class="rang" aria-hidden="true">2</span><span class="libelle">{{ libelles.A_VALIDER_DAF }}</span><span class="n">{{ nombre('A_VALIDER_DAF') }}</span>
      </button>
      <i class="pi pi-angle-right fleche" aria-hidden="true"></i>
      <span class="fin">
        <button type="button" class="etape remise" [attr.aria-pressed]="actif() === 'A_RECUPERER_SECRETARIAT'" (click)="choisir.emit('A_RECUPERER_SECRETARIAT')">
          <span class="rang" aria-hidden="true">3</span><span class="libelle">{{ libelles.A_RECUPERER_SECRETARIAT }}</span><span class="n">{{ nombre('A_RECUPERER_SECRETARIAT') }}</span>
        </button>
        <span class="ou">ou</span>
        <button type="button" class="etape remise" [attr.aria-pressed]="actif() === 'A_DEPOSER_PORTAIL'" (click)="choisir.emit('A_DEPOSER_PORTAIL')">
          <span class="libelle">{{ libelles.A_DEPOSER_PORTAIL }}</span><span class="n">{{ nombre('A_DEPOSER_PORTAIL') }}</span>
        </button>
      </span>
      <button type="button" class="etape refus" [attr.aria-pressed]="actif() === 'REFUSEE'" (click)="choisir.emit('REFUSEE')">
        <span class="libelle">Refusées</span><span class="n">{{ nombre('REFUSEE') }}</span>
      </button>
    </nav>`,
  styles: [`
    :host { display: block; }
    .frise { display: flex; flex-wrap: wrap; align-items: center; gap: var(--space-2); margin: 7px; padding: .7rem .8rem;
      background: var(--color-surface); border-radius: 18px;
      box-shadow: var(--dc-coque, 0 0 0 1px var(--color-border)), var(--dc-ombre, none), var(--dc-reflet, none); }
    .etape { display: inline-flex; align-items: center; gap: var(--space-2); min-height: 2.5rem; padding: 0 var(--space-3);
      border: 0; border-radius: var(--radius-full); background: transparent; color: var(--color-text-primary);
      box-shadow: inset 0 0 0 1px var(--dc-filet, var(--color-border));
      font: inherit; font-size: var(--text-base); font-weight: 550; cursor: pointer;
      transition: background-color .35s cubic-bezier(.32,.72,0,1), box-shadow .35s cubic-bezier(.32,.72,0,1), transform .35s cubic-bezier(.32,.72,0,1); }
    .etape:hover { background: var(--dc-voile, var(--color-surface-2)); }
    .etape:active { transform: scale(.97); }
    .etape:focus-visible { outline: 2px solid var(--color-border-focus); outline-offset: 2px; }
    .etape[aria-pressed='true'] { background: var(--primary-color, #6366f1); color: var(--primary-color-text, #fff); box-shadow: none; }
    .etape[aria-pressed='true'] .rang { background: rgba(255, 255, 255, .22); color: inherit; }
    .etape[aria-pressed='true'] .n, .etape[aria-pressed='true'] span { color: inherit; }
    .rang { display: grid; place-items: center; width: 1.25rem; height: 1.25rem; border-radius: var(--radius-full); font-size: var(--text-sm);
      background: var(--color-neutral-light); color: var(--color-neutral-text); }
    .n { font-variant-numeric: tabular-nums; font-weight: 700; }
    .attente .n { color: var(--color-warning-text); }
    .refus .n { color: var(--color-danger-text); }
    .separateur { width: 1px; height: 1.5rem; background: var(--dc-filet, var(--color-border)); margin: 0 var(--space-1); }
    .fleche, .ou { color: var(--color-text-secondary); }
    .ou { font-size: var(--text-sm); }
    .fin { display: inline-flex; flex-wrap: wrap; align-items: center; gap: var(--space-2); }
    .refus { margin-left: auto; }
    @media (max-width: 700px) {
      .fleche, .separateur { display: none; }
      .refus { margin-left: 0; }
    }
  `],
})
export class FriseCircuitComponent {
  readonly compteurs = input<Record<StatutDemande, number> | null>(null);
  readonly actif = input<FiltreStatut>('');
  readonly choisir = output<FiltreStatut>();
  readonly libelles = LIBELLES_STATUT;
  readonly total = computed(() => {
    const compteurs = this.compteurs();
    return compteurs ? STATUTS_DU_CIRCUIT.reduce((somme, statut) => somme + compteurs[statut], 0) : null;
  });

  nombre(statut: StatutDemande): number | string { return this.compteurs()?.[statut] ?? '–'; }
}
