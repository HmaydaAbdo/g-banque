import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { InputSwitchModule } from 'primeng/inputswitch';
import { DialogModule } from 'primeng/dialog';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { SkeletonModule } from 'primeng/skeleton';
import { MessageService } from 'primeng/api';
import { finalize } from 'rxjs/operators';

import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { EmailsCourrierBanque } from '../../../comptes-bancaire/dtos/EmailsCourrierBanque';

/** Format accepté : adresses séparées par une virgule ou un point-virgule (vide autorisé), même règle que le serveur. */
export const ADRESSES_EMAIL = /^$|^[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+(\s*[,;]\s*[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+)*$/;

/** Valide la liste d'adresses sans tenir compte des espaces en début et en fin de saisie. */
export const adressesValides: ValidatorFn = control => ADRESSES_EMAIL.test(String(control.value ?? '').trim()) ? null : { pattern: true };

/**
 * Onglet « Courrier aux banques » (GBAN-83) : adresses mises en copie de chaque courrier (administrateur système) et
 * adresses de chaque banque, destinataires du courrier de ses demandes de caution (Finance et administrateur ; Marchés
 * les consulte).
 */
@Component({
  selector: 'app-onglet-courrier-caution',
  standalone: true,
  imports: [FormsModule, ReactiveFormsModule, ButtonModule, InputTextModule, InputSwitchModule, DialogModule, TableModule, TooltipModule, SkeletonModule],
  styles: [`
    :host { display: contents; }
    .adresses { word-break: break-word; }
  `],
  template: `
<section class="pg-section" aria-labelledby="titre-copies">
  <div class="pg-section__head">
    <h3 id="titre-copies" class="pg-section__title">Adresses en copie</h3>
  </div>
  <p class="pg-section__desc">
    Secrétariat, agent Finance et agent Marchés : ces adresses préremplissent le champ « En copie » de chaque courrier envoyé
    à une banque et restent modifiables à chaque envoi.
  </p>
  @if (chargementCopies) {
    <p-skeleton height="2.5rem" aria-label="Chargement des adresses en copie"></p-skeleton>
  } @else if (erreurCopies) {
    <div class="flex align-items-center gap-3 flex-wrap" role="alert">
      <span class="text-sm text-700">Les adresses en copie n’ont pas pu être chargées.</span>
      <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="chargerCopies()"></button>
    </div>
  } @else if (estAdmin) {
    <form [formGroup]="copiesForm" (ngSubmit)="enregistrerCopies()" class="flex align-items-end gap-3 flex-wrap">
      <div class="flex flex-column gap-1 flex-1" style="min-width: min(100%, 20rem)">
        <label for="copies" class="text-sm font-medium text-700">Adresses mises en copie</label>
        <input type="text" pInputText id="copies" formControlName="copies" class="w-full"
               placeholder="secretariat@staport.ma, finance@staport.ma" />
      </div>
      <button pButton type="submit" label="Enregistrer" icon="pi pi-check"
              [loading]="enregistrementCopies" [disabled]="enregistrementCopies"></button>
    </form>
    @if (copiesForm.controls.copies.invalid && copiesForm.controls.copies.touched) {
      <small class="p-error">Adresses invalides : séparez-les par une virgule ou un point-virgule.</small>
    } @else {
      <small class="text-color-secondary">Séparées par une virgule ou un point-virgule. Vide : aucune copie.</small>
    }
  } @else {
    <p class="m-0 adresses"><span class="text-700">Adresses en copie : </span><strong class="text-900">{{ copies || 'aucune' }}</strong></p>
    <p class="pg-section__readonly">Lecture seule : modifiable par l’administrateur système.</p>
  }
</section>

<section class="pg-section" aria-labelledby="titre-banques">
  <div class="pg-section__head">
    <h3 id="titre-banques" class="pg-section__title">Adresses des banques
      @if (!chargementBanques && !erreurBanques) { <span class="pg-section__count">{{ banques.length }}</span> }
    </h3>
  </div>
  <p class="pg-section__desc">
    Destinataires proposés à l’envoi du courrier d’une demande de caution à la banque. « Demande remplie à la main » : la
    banque refuse les demandes préremplies ; son formulaire vierge est rempli à la main, signé, scanné puis joint à la demande
    (modèle standard uniquement).
  </p>
  <div class="pg-table">
    <p-table [value]="erreurBanques ? [] : banques" [loading]="chargementBanques" [showLoader]="false" dataKey="banqueId"
             styleClass="p-datatable-sm" [rowHover]="true">
      <ng-template pTemplate="header">
        <tr>
          <th scope="col">Banque</th>
          <th scope="col">Adresses e-mail</th>
          <th scope="col" class="white-space-nowrap">Demande remplie à la main</th>
          @if (peutModifierBanques) { <th scope="col" class="text-center" style="width: 6rem">Actions</th> }
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-banque>
        <tr>
          <td class="text-900 font-medium white-space-nowrap">{{ banque.nom }}</td>
          <td class="adresses">{{ banque.emailsCourrier || '—' }}</td>
          <td>
            @if (estAdmin) {
              <p-inputSwitch [ngModel]="banque.demandeManuscrite" (onChange)="basculerManuscrite(banque, $event.checked)"
                             [disabled]="manuscriteEnCours === banque.banqueId" [ariaLabel]="'Demande de ' + banque.nom + ' remplie à la main'"></p-inputSwitch>
            } @else {
              {{ banque.demandeManuscrite ? 'Oui' : '—' }}
            }
          </td>
          @if (peutModifierBanques) {
            <td>
              <div class="flex justify-content-center">
                <button pButton type="button" icon="pi pi-pencil" [rounded]="true" [text]="true" severity="secondary"
                        pTooltip="Modifier les adresses" tooltipPosition="top" [attr.aria-label]="'Modifier les adresses de ' + banque.nom"
                        (click)="ouvrirBanque(banque)"></button>
              </div>
            </td>
          }
        </tr>
      </ng-template>
      <ng-template pTemplate="loadingbody">
        <tr><td [attr.colspan]="colonnes" class="text-center p-4 text-500 text-sm">
          <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des banques…</td></tr>
      </ng-template>
      <ng-template pTemplate="emptymessage">
        <tr><td [attr.colspan]="colonnes">
          @if (erreurBanques) {
            <div class="flex flex-column align-items-center gap-2 py-4" role="alert">
              <span class="text-700 text-sm">Les banques n’ont pas pu être chargées.</span>
              <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="chargerBanques()"></button>
            </div>
          } @else {
            <div class="text-center py-4 text-500 text-sm">Aucune banque enregistrée.</div>
          }
        </td></tr>
      </ng-template>
    </p-table>
  </div>
  @if (!peutModifierBanques) { <p class="pg-section__readonly">Lecture seule : modifiable par Finance et l’administrateur système.</p> }
</section>

<p-dialog [(visible)]="dialogueVisible" [header]="'Adresses de ' + (banqueEnCours?.nom ?? '')" [modal]="true" [draggable]="false"
          styleClass="pg-dialog" [style]="{ width: '32rem' }" [breakpoints]="{ '640px': '95vw' }">
  <form [formGroup]="banqueForm" (ngSubmit)="enregistrerBanque()" class="flex flex-column gap-1">
    <label for="emails-banque" class="text-sm font-medium text-700">Adresses e-mail</label>
    <input type="text" pInputText id="emails-banque" formControlName="emailsCourrier" class="w-full" placeholder="caution@banque.ma, agence@banque.ma" />
    @if (banqueForm.controls.emailsCourrier.invalid && banqueForm.controls.emailsCourrier.touched) {
      <small class="p-error">Adresses invalides : séparez-les par une virgule ou un point-virgule (500 caractères au plus).</small>
    } @else {
      <small class="text-color-secondary">Séparées par une virgule ou un point-virgule. Vide : aucune adresse.</small>
    }
  </form>
  <ng-template pTemplate="footer">
    <button pButton type="button" label="Annuler" class="p-button-text p-button-secondary" (click)="dialogueVisible = false"></button>
    <button pButton type="button" label="Enregistrer" icon="pi pi-check" [loading]="enregistrementBanque"
            [disabled]="enregistrementBanque || banqueForm.invalid" (click)="enregistrerBanque()"></button>
  </ng-template>
</p-dialog>`
})
export class OngletCourrierCautionComponent implements OnInit {

  private readonly parametres = inject(ParametresCautionService);
  private readonly banqueService = inject(BanqueService);
  private readonly messageService = inject(MessageService);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);

  readonly estAdmin = this.auth.isSystemAdmin();
  /** Même règle que le serveur : Finance (membre ou directeur) ou administrateur système. */
  readonly peutModifierBanques = this.estAdmin || this.auth.belongsToDepartment('Finance');

  readonly copiesForm = this.fb.nonNullable.group({ copies: ['', [Validators.maxLength(1000), adressesValides]] });
  readonly banqueForm = this.fb.nonNullable.group({ emailsCourrier: ['', [Validators.maxLength(500), adressesValides]] });

  copies = '';
  chargementCopies = false;
  erreurCopies = false;
  enregistrementCopies = false;

  banques: EmailsCourrierBanque[] = [];
  chargementBanques = false;
  erreurBanques = false;

  dialogueVisible = false;
  banqueEnCours: EmailsCourrierBanque | null = null;
  enregistrementBanque = false;

  /** Banque dont le réglage « demande remplie à la main » est en cours d'enregistrement. */
  manuscriteEnCours: number | null = null;

  get colonnes(): number {
    return this.peutModifierBanques ? 4 : 3;
  }

  ngOnInit(): void {
    this.chargerCopies();
    this.chargerBanques();
  }

  chargerCopies(): void {
    this.chargementCopies = true;
    this.erreurCopies = false;
    this.parametres.getCourrier().pipe(finalize(() => this.chargementCopies = false)).subscribe({
      next: courrier => this.afficherCopies(courrier.copies ?? ''),
      error: () => this.erreurCopies = true,
    });
  }

  chargerBanques(): void {
    this.chargementBanques = true;
    this.erreurBanques = false;
    this.banqueService.listerEmailsCourrier().pipe(finalize(() => this.chargementBanques = false)).subscribe({
      next: banques => this.banques = banques,
      error: () => this.erreurBanques = true,
    });
  }

  enregistrerCopies(): void {
    this.copiesForm.markAllAsTouched();
    if (this.copiesForm.invalid) return;
    this.enregistrementCopies = true;
    this.parametres.modifierCourrier({ copies: this.copiesForm.getRawValue().copies.trim() })
      .pipe(finalize(() => this.enregistrementCopies = false))
      .subscribe(courrier => {
        this.afficherCopies(courrier.copies ?? '');
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Adresses en copie enregistrées.' });
      });
  }

  ouvrirBanque(banque: EmailsCourrierBanque): void {
    this.banqueEnCours = banque;
    this.banqueForm.reset({ emailsCourrier: banque.emailsCourrier ?? '' });
    this.dialogueVisible = true;
  }

  enregistrerBanque(): void {
    this.banqueForm.markAllAsTouched();
    if (this.banqueForm.invalid || !this.banqueEnCours || this.enregistrementBanque) return;
    this.enregistrementBanque = true;
    this.banqueService.modifierEmailsCourrier(this.banqueEnCours.banqueId, this.banqueForm.getRawValue().emailsCourrier.trim())
      .pipe(finalize(() => this.enregistrementBanque = false))
      .subscribe(modifiee => {
        this.banques = this.banques.map(b => b.banqueId === modifiee.banqueId ? modifiee : b);
        this.dialogueVisible = false;
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: `Adresses de ${modifiee.nom} enregistrées.` });
      });
  }

  /** Active ou désactive l'exigence d'une demande remplie à la main pour une banque (administrateur système). */
  basculerManuscrite(banque: EmailsCourrierBanque, actif: boolean): void {
    this.manuscriteEnCours = banque.banqueId;
    this.banqueService.modifierDemandeManuscrite(banque.banqueId, actif)
      .pipe(finalize(() => this.manuscriteEnCours = null))
      .subscribe({
        next: modifiee => {
          this.banques = this.banques.map(b => b.banqueId === modifiee.banqueId ? modifiee : b);
          this.messageService.add({ severity: 'success', summary: 'Succès', detail: modifiee.demandeManuscrite
            ? `${modifiee.nom} : demande remplie à la main exigée.` : `${modifiee.nom} : demande remplie à la main non exigée.` });
        },
        error: () => this.banques = this.banques.map(b => b.banqueId === banque.banqueId ? { ...b } : b),
      });
  }

  private afficherCopies(copies: string): void {
    this.copies = copies;
    this.copiesForm.reset({ copies });
  }
}
