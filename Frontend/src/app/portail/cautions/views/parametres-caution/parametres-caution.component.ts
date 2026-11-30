import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { TagModule } from 'primeng/tag';
import { MessageService, MenuItem } from 'primeng/api';
import { ToastModule } from 'primeng/toast';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { JoursFeriesCautionComponent } from './jours-feries-caution.component';

/** Format accepté : adresses séparées par une virgule ou un point-virgule (vide autorisé) — même règle que le serveur. */
export const ADRESSES_EMAIL = /^$|^[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+(\s*[,;]\s*[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+)*$/;

/** Valide la liste d'adresses sans tenir compte des espaces en début et en fin de saisie. */
const adressesValides: ValidatorFn = control => ADRESSES_EMAIL.test(String(control.value ?? '').trim()) ? null : { pattern: true };

/**
 * Paramètres du domaine Caution (GBAN-80, GBAN-82) : délai avant l'ouverture, jours fériés et adresses en copie du
 * courrier aux banques.
 * Visible de tout le module Caution ; chaque section n'est modifiable que par l'administrateur système, les autres
 * utilisateurs la voient en lecture seule.
 */
@Component({
  selector: 'app-parametres-caution',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ButtonModule, InputTextModule, BreadcrumbModule, TagModule, ToastModule,
    JoursFeriesCautionComponent],
  providers: [MessageService],
  styles: [`
    .param-card { box-shadow: var(--shadow-sm); }
    .param-titre { font-size: var(--text-section); }
    .param-valeur { font-variant-numeric: tabular-nums; }
    .param-delai { width: 6rem; text-align: right; font-variant-numeric: tabular-nums; }
  `],
  template: `
<p-toast position="center"></p-toast>

<div class="flex flex-column w-full h-full overflow-y-scroll gap-3 p-3 pb-6">
  <div class="pg-header">
    <div class="pg-header__left">
      <h2 class="pg-header__title">Paramètres des cautions</h2>
      <p-breadcrumb [model]="items" styleClass="border-none p-0"
                    [style]="{'background':'transparent','padding':'0','font-size':'var(--text-breadcrumb)'}"></p-breadcrumb>
    </div>
  </div>
  <p class="m-0 text-color-secondary text-sm">
    Tous les réglages du domaine Caution. Chaque section indique qui peut la modifier ; les autres utilisateurs la voient en lecture seule.
  </p>

  @if (loading) {
    <div class="surface-card border-round-xl border-1 surface-border p-4 text-center text-500 text-sm param-card">
      <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des paramètres…
    </div>
  } @else if (erreur) {
    <div class="surface-card border-round-xl border-1 surface-border p-4 text-center text-sm param-card" role="alert">
      <p class="m-0 mb-3 text-700">Les paramètres n’ont pas pu être chargés.</p>
      <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-outlined" (click)="charger()"></button>
    </div>
  } @else {
    <section class="surface-card border-round-xl border-1 surface-border p-3 param-card" aria-labelledby="titre-delai">
      <div class="flex align-items-center justify-content-between gap-2 flex-wrap mb-2">
        <h3 id="titre-delai" class="text-900 font-bold m-0 param-titre"><i class="pi pi-calendar mr-2 text-500" aria-hidden="true"></i>Délai avant l’ouverture</h3>
        <p-tag severity="secondary" value="Modifiable par l’administrateur"></p-tag>
      </div>
      <p class="m-0 mb-3 text-sm text-color-secondary">
        La date souhaitée proposée pour une demande est la date d’ouverture moins ce nombre de jours ouvrés (samedis, dimanches et
        jours fériés ci-dessous exclus). Si cette date est déjà passée, l’application propose le prochain jour ouvré et
        signale la demande comme urgente. La date reste modifiable dans chaque demande.
      </p>
      @if (estAdmin) {
        <form [formGroup]="delaiForm" (ngSubmit)="enregistrerDelai()" class="flex flex-column gap-3">
          <div class="field mb-0">
            <label for="delai" class="block text-sm font-medium text-700 mb-1">Nombre de jours ouvrés <span class="text-red-500">*</span></label>
            <div class="flex align-items-center gap-2">
              <input pInputText id="delai" type="number" min="1" max="30" step="1" formControlName="delaiJoursOuvres" class="param-delai"
                     aria-describedby="delai-aide" />
              <span>jours ouvrés</span>
            </div>
            @if (delaiForm.controls.delaiJoursOuvres.invalid && delaiForm.controls.delaiJoursOuvres.touched) {
              <small class="p-error block">Saisissez un nombre entier de 1 à 30.</small>
            }
            <small id="delai-aide" class="block text-color-secondary mt-1">Entre 1 et 30. Un changement vaut pour les demandes créées ensuite ; les dates souhaitées déjà saisies ne bougent pas.</small>
          </div>
          <div class="flex justify-content-end">
            <button pButton type="submit" label="Enregistrer le délai" icon="pi pi-check" [loading]="enregistrementDelai" [disabled]="enregistrementDelai"></button>
          </div>
        </form>
      } @else {
        <p class="m-0"><span class="text-700">Délai en vigueur : </span><strong class="text-900 param-valeur">{{ delaiJoursOuvres }} jours ouvrés</strong></p>
      }
    </section>

    <app-jours-feries-caution></app-jours-feries-caution>

    <section class="surface-card border-round-xl border-1 surface-border p-3 param-card" aria-labelledby="titre-copies">
      <div class="flex align-items-center justify-content-between gap-2 flex-wrap mb-2">
        <h3 id="titre-copies" class="text-900 font-bold m-0 param-titre"><i class="pi pi-envelope mr-2 text-500" aria-hidden="true"></i>Courrier aux banques : adresses en copie</h3>
        <p-tag severity="secondary" value="Modifiable par l’administrateur"></p-tag>
      </div>
      <p class="m-0 mb-3 text-sm text-color-secondary">
        Secrétariat, agent Finance et agent Marchés : ces adresses préremplissent le champ « En copie » à l’envoi d’un courrier à une banque
        et restent modifiables à chaque envoi. Les destinataires de la banque se renseignent sur la fiche de chaque compte bancaire.
      </p>
      @if (estAdmin) {
        <form [formGroup]="copiesForm" (ngSubmit)="enregistrerCopies()" class="flex flex-column gap-3">
          <div class="field mb-0">
            <label for="copies" class="block text-sm font-medium text-700 mb-1">Adresses mises en copie de chaque courrier</label>
            <input type="text" pInputText id="copies" formControlName="copies" class="w-full" placeholder="secretariat@staport.ma, finance@staport.ma, marches@staport.ma" />
            @if (copiesForm.controls.copies.invalid && copiesForm.controls.copies.touched) {
              <small class="p-error block">Adresses invalides : séparez-les par une virgule ou un point-virgule.</small>
            }
          </div>
          <div class="flex justify-content-end">
            <button pButton type="submit" label="Enregistrer les adresses" icon="pi pi-check" [loading]="enregistrementCopies" [disabled]="enregistrementCopies"></button>
          </div>
        </form>
      } @else {
        <p class="m-0"><span class="text-700">Adresses en copie : </span><strong class="text-900">{{ copies || 'aucune' }}</strong></p>
      }
    </section>
  }
</div>`
})
export class ParametresCautionComponent implements OnInit {

  private readonly service = inject(ParametresCautionService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly fb = inject(FormBuilder);

  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { label: 'Les Cautions' },
    { label: 'Paramètres' }
  ];

  readonly estAdmin = this.auth.isSystemAdmin();

  readonly delaiForm = this.fb.nonNullable.group({
    delaiJoursOuvres: [3, [Validators.required, Validators.min(1), Validators.max(30), Validators.pattern(/^\d+$/)]],
  });
  readonly copiesForm = this.fb.nonNullable.group({ copies: ['', [Validators.maxLength(1000), adressesValides]] });

  loading = false;
  erreur = false;
  enregistrementDelai = false;
  enregistrementCopies = false;
  delaiJoursOuvres = 0;
  copies = '';

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.loading = true;
    this.erreur = false;
    forkJoin({ parametres: this.service.getParametres(), courrier: this.service.getCourrier() })
      .pipe(finalize(() => this.loading = false))
      .subscribe({
        next: ({ parametres, courrier }) => {
          this.delaiJoursOuvres = parametres.delaiJoursOuvres;
          this.copies = courrier.copies ?? '';
          this.delaiForm.setValue({ delaiJoursOuvres: parametres.delaiJoursOuvres });
          this.copiesForm.setValue({ copies: this.copies });
        },
        error: () => this.erreur = true,
      });
  }

  enregistrerDelai(): void {
    this.delaiForm.markAllAsTouched();
    if (this.delaiForm.invalid) return;
    this.enregistrementDelai = true;
    this.service.modifierDelai({ delaiJoursOuvres: Number(this.delaiForm.getRawValue().delaiJoursOuvres) })
      .pipe(finalize(() => this.enregistrementDelai = false))
      .subscribe(parametres => {
        this.delaiJoursOuvres = parametres.delaiJoursOuvres;
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: `Délai enregistré : ${parametres.delaiJoursOuvres} jours ouvrés.` });
      });
  }

  enregistrerCopies(): void {
    this.copiesForm.markAllAsTouched();
    if (this.copiesForm.invalid) return;
    this.enregistrementCopies = true;
    this.service.modifierCourrier({ copies: this.copiesForm.getRawValue().copies.trim() })
      .pipe(finalize(() => this.enregistrementCopies = false))
      .subscribe(courrier => {
        this.copies = courrier.copies;
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Adresses en copie enregistrées.' });
      });
  }
}
