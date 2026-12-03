import { Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';

/**
 * Fenêtre de refus d'une ou plusieurs demandes de caution par la DT ou la DAF : motif obligatoire (500 caractères au
 * plus), refus définitif. Partagée par la liste des demandes et la validation DAF.
 */
@Component({
  selector: 'app-refus-demandes',
  standalone: true,
  imports: [FormsModule, DialogModule],
  template: `
    <p-dialog [(visible)]="visible" [modal]="true" [draggable]="false" [style]="{ width: 'min(34rem, 96vw)' }"
              [header]="'Refuser ' + (nombre() > 1 ? nombre() + ' demandes' : 'la demande')" (onHide)="motif = ''">
      <div class="refus">
        <p class="avertissement"><i class="pi pi-exclamation-triangle" aria-hidden="true"></i>
          Le refus est définitif : {{ nombre() > 1 ? 'ces demandes ne pourront plus être validées' : 'la demande ne pourra plus être validée' }}.
          Marchés devra saisir une nouvelle demande si besoin.</p>
        <label class="champ"><span>Motif du refus <b aria-hidden="true">*</b></span>
          <textarea rows="4" maxlength="500" [(ngModel)]="motif" placeholder="Expliquez la raison du refus à Marchés"></textarea>
          <small>{{ motif.length }} / 500</small>
        </label>
      </div>
      <ng-template pTemplate="footer">
        <button type="button" class="bouton secondaire" (click)="visible.set(false)">Annuler</button>
        <button type="button" class="bouton danger" [disabled]="!motif.trim() || enCours()" (click)="confirmer.emit(motif.trim())">
          <i class="pi pi-times-circle" aria-hidden="true"></i> {{ enCours() ? 'Refus…' : 'Refuser' }}</button>
      </ng-template>
    </p-dialog>`,
  styles: [`.refus{display:grid;gap:1rem}.avertissement{margin:0;display:flex;gap:.6rem;padding:.75rem 1rem;border-radius:var(--border-radius);background:color-mix(in srgb,var(--orange-500,#f59e0b) 14%,var(--surface-card));color:var(--text-color)}.champ{display:grid;gap:.35rem}.champ textarea{padding:.65rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color);font:inherit;resize:vertical}.champ small{color:var(--text-color-secondary);justify-self:end}.bouton{display:inline-flex;gap:.5rem;align-items:center;border:0;background:var(--primary-color);color:var(--primary-color-text);padding:.7rem 1rem;border-radius:var(--border-radius);font:inherit;font-weight:700;cursor:pointer}.bouton.secondaire{background:transparent;color:var(--text-color);border:1px solid var(--surface-border)}.bouton.danger{background:var(--red-600,#dc2626);color:#fff}.bouton:disabled{opacity:.5;cursor:default}`],
})
export class RefusDemandesComponent {
  readonly visible = model(false);
  readonly nombre = input(1);
  readonly enCours = input(false);
  readonly confirmer = output<string>();
  motif = '';
}
