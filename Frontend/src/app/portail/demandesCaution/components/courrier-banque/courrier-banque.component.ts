import { Component, inject, model } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { ApercuCourrier } from '../../dtos/circuit-demande.dto';
import { CircuitDemandeService } from '../../services/circuit-demande.service';

/**
 * Courrier à la banque d'une demande validée par la DAF (service Finance) : aperçu du corps standard, destinataires et
 * copies modifiables, pièce jointe = le modèle (standard de la banque ou spécifique), historique des envois. Le document
 * interne de la demande n'est jamais joint.
 */
@Component({
  selector: 'app-courrier-banque',
  standalone: true,
  imports: [DatePipe, FormsModule, DialogModule],
  template: `
    <p-dialog [(visible)]="visible" [modal]="true" [style]="{ width: 'min(52rem, 96vw)' }" header="Courrier à la banque" [draggable]="false">
      @if (apercu; as a) {
        <div class="courrier">
          <p class="courrier-banque"><i class="pi pi-building-columns" aria-hidden="true"></i> {{ a.banqueNom }} · DC-{{ a.demandeId }}</p>
          @if (a.envois.length) {
            <ul class="historique" aria-label="Courriers déjà envoyés">
              @for (envoi of a.envois; track envoi.id) { <li>Envoyé le {{ envoi.envoyeLe | date:'dd/MM/yyyy HH:mm' }} à {{ envoi.destinataires }} (par {{ envoi.envoyePar }})</li> }
            </ul>
          }
          <label class="champ"><span>Destinataire(s) — adresses séparées par une virgule ou un point-virgule <b>*</b></span><input type="text" [(ngModel)]="destinataires" placeholder="agence@banque.ma"></label>
          <label class="champ"><span>En copie (Finance, Marchés, secrétariat…)</span><input type="text" [(ngModel)]="copies" placeholder="finance@staport.ma, marches@staport.ma"></label>
          <p class="champ-aide">Les destinataires viennent des paramètres de la banque, les copies du paramétrage : vous pouvez les modifier pour cet envoi.</p>
          <p class="objet"><strong>Objet :</strong> {{ a.objet }}</p>
          <div class="apercu" [innerHTML]="a.corpsHtml"></div>
          <p class="pieces"><strong>Pièce jointe :</strong> @for (piece of a.piecesJointes; track piece) { <span><i class="pi pi-paperclip" aria-hidden="true"></i> {{ piece }}</span> }</p>
        </div>
      }
      <!-- Hors du bloc @if : PrimeNG ne trouve pas un gabarit « footer » placé dans un bloc de contrôle. -->
      <ng-template pTemplate="footer">
        <button type="button" class="bouton secondaire" (click)="visible.set(false)">Annuler</button>
        <button type="button" class="bouton" [disabled]="envoiEnCours || !apercu || !destinataires.trim()" (click)="envoyer()"><i class="pi pi-send" aria-hidden="true"></i> {{ envoiEnCours ? 'Envoi…' : (apercu?.dejaEnvoye ? 'Renvoyer le courrier' : 'Envoyer le courrier') }}</button>
      </ng-template>
    </p-dialog>`,
  styles: [`.courrier{display:grid;gap:.75rem}.courrier-banque{font-weight:700;margin:0}.historique{margin:0;padding:.6rem 1rem .6rem 1.8rem;border-radius:var(--border-radius);background:var(--surface-ground);color:var(--text-color-secondary);font-size:.88rem}.champ{display:grid;gap:.3rem}.champ input{padding:.6rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color)}.champ-aide{margin:0;font-size:.8rem;color:var(--text-color-secondary)}.objet,.pieces{margin:0}.pieces span{margin-left:.5rem}.apercu{border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1rem;background:#fff;color:#1f2933;max-height:18rem;overflow:auto}:host ::ng-deep .apercu *{color:#1f2933}:host ::ng-deep .apercu td{border:0}.bouton{display:inline-flex;gap:.5rem;align-items:center;border:0;background:var(--primary-color);color:var(--primary-color-text);padding:.7rem 1rem;border-radius:var(--border-radius);font:inherit;font-weight:700;cursor:pointer}.bouton.secondaire{background:transparent;color:var(--text-color);border:1px solid var(--surface-border)}.bouton:disabled{opacity:.5;cursor:default}`],
})
export class CourrierBanqueComponent {
  private readonly circuit = inject(CircuitDemandeService);
  private readonly messages = inject(MessageService);

  readonly visible = model(false);
  apercu: ApercuCourrier | null = null;
  destinataires = '';
  copies = '';
  envoiEnCours = false;

  /** Prépare l'aperçu du courrier de cette demande puis ouvre la fenêtre. */
  ouvrir(demandeId: number): void {
    this.circuit.apercuCourrier(demandeId).subscribe(apercu => {
      this.apercu = apercu;
      this.destinataires = apercu.destinatairesSuggeres;
      this.copies = apercu.copiesSuggerees;
      this.visible.set(true);
    });
  }

  envoyer(): void {
    if (!this.apercu) return;
    this.envoiEnCours = true;
    this.circuit.envoyerCourrier(this.apercu.demandeId, this.destinataires, this.copies).subscribe({
      next: envoi => {
        this.envoiEnCours = false;
        this.visible.set(false);
        this.messages.add({ severity: 'success', summary: 'Courrier envoyé', detail: `Envoyé à ${envoi.destinataires}.` });
      },
      error: () => { this.envoiEnCours = false; },
    });
  }
}
