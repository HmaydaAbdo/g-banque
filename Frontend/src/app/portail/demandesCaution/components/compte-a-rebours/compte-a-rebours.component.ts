import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { TagModule } from 'primeng/tag';
import { CompteARebours } from '../../dtos/demande-caution-create.dto';

/**
 * Étiquette du compte à rebours avant l'ouverture de l'appel d'offres (GBAN-81), calculé par le serveur :
 * gris « J-12 » dans les délais, orange « J-2 · urgent » dans les N jours ouvrés, rouge « Dépassée » après l'ouverture.
 * Sans date d'ouverture, rien n'est affiché.
 */
@Component({
  selector: 'app-compte-a-rebours',
  standalone: true,
  imports: [TagModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `@if (valeur) {<p-tag [value]="libelle" [severity]="severite" [styleClass]="valeur.urgence === 'DANS_LES_DELAIS' ? 'rebours rebours-neutre' : 'rebours'"></p-tag>}`,
  // Dans les délais : une information, pas une alerte. Puce grise discrète (maquette GBAN-81) au lieu du gris plein du thème.
  styles: [':host{display:inline-block}:host ::ng-deep .rebours{font-variant-numeric:tabular-nums;white-space:nowrap}:host ::ng-deep .p-tag.rebours-neutre{background:var(--color-neutral-light);color:var(--color-neutral-text)}'],
})
export class CompteAReboursComponent {
  @Input() valeur: CompteARebours | null | undefined = null;

  get libelle(): string {
    const v = this.valeur;
    if (!v) return '';
    if (v.urgence === 'DEPASSEE') return 'Dépassée';
    const jours = v.jours === 0 ? 'Aujourd’hui' : `J-${v.jours}`;
    return v.urgence === 'URGENTE' ? `${jours} · urgent` : jours;
  }

  get severite(): 'danger' | 'warning' | 'secondary' {
    const urgence = this.valeur?.urgence;
    return urgence === 'DEPASSEE' ? 'danger' : urgence === 'URGENTE' ? 'warning' : 'secondary';
  }
}
