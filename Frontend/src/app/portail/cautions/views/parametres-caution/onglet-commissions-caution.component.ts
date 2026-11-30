import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputNumberModule } from 'primeng/inputnumber';
import { DropdownModule } from 'primeng/dropdown';
import { DialogModule } from 'primeng/dialog';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { SkeletonModule } from 'primeng/skeleton';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ConfirmationService, MessageService } from 'primeng/api';
import { finalize } from 'rxjs/operators';

import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { CautionCommissionConfigService } from '../../service/caution-commission-config.service';
import { CautionCommissionConfigResponse } from '../../dtos/CautionCommissionConfigResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';

/**
 * Onglet « Commissions » (GBAN-83) : taux de TVA des commissions sur cautions et règles de commission de chaque banque
 * (montant minimum, diviseur du prorata journalier). Lu par Finance et Marchés, modifié par l'administrateur système.
 */
@Component({
  selector: 'app-onglet-commissions-caution',
  standalone: true,
  imports: [DecimalPipe, ReactiveFormsModule, ButtonModule, InputNumberModule, DropdownModule, DialogModule, TableModule,
    TooltipModule, SkeletonModule, ConfirmDialogModule],
  providers: [ConfirmationService],
  styles: [`
    :host { display: contents; }
    .montant { font-variant-numeric: tabular-nums; white-space: nowrap; }
  `],
  template: `
<p-confirmDialog></p-confirmDialog>

<section class="pg-section" aria-labelledby="titre-tva">
  <div class="pg-section__head">
    <h3 id="titre-tva" class="pg-section__title">Taux de TVA des commissions</h3>
  </div>
  <p class="pg-section__desc">
    Appliqué à chaque commission sur caution calculée après son enregistrement. Les commissions déjà calculées gardent leur TVA.
  </p>
  @if (chargementTva) {
    <p-skeleton width="12rem" height="2.5rem" aria-label="Chargement du taux de TVA"></p-skeleton>
  } @else if (erreurTva) {
    <div class="flex align-items-center gap-3 flex-wrap" role="alert">
      <span class="text-sm text-700">Le taux de TVA n’a pas pu être chargé.</span>
      <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="chargerTva()"></button>
    </div>
  } @else if (estAdmin) {
    <form [formGroup]="tvaForm" (ngSubmit)="enregistrerTva()" class="flex align-items-end gap-3 flex-wrap">
      <div class="flex flex-column gap-1">
        <label for="taux-tva" class="text-sm font-medium text-700">Taux <span class="text-red-500">*</span></label>
        <p-inputNumber inputId="taux-tva" formControlName="tauxTvaCommission" mode="decimal" locale="fr-FR" suffix=" %"
                       [min]="0" [max]="100" [minFractionDigits]="0" [maxFractionDigits]="2" [inputStyle]="{ width: '8rem' }"></p-inputNumber>
      </div>
      <button pButton type="submit" label="Enregistrer" icon="pi pi-check"
              [loading]="enregistrementTva" [disabled]="enregistrementTva"></button>
    </form>
    @if (tvaForm.invalid && tvaForm.touched) {
      <small class="p-error">Saisissez un taux de 0 à 100 %, deux décimales au plus.</small>
    } @else {
      <small class="text-color-secondary">De 0 à 100 %. La modification est tracée.</small>
    }
  } @else {
    <p class="m-0"><span class="text-700">Taux en vigueur : </span><strong class="text-900 montant">{{ tauxTva | number:'1.0-2' }} %</strong></p>
  }
</section>

<section class="pg-section" aria-labelledby="titre-regles">
  <div class="pg-section__head">
    <h3 id="titre-regles" class="pg-section__title">Règles par banque
      @if (!chargementRegles && !erreurRegles) { <span class="pg-section__count">{{ regles.length }}</span> }
    </h3>
    @if (estAdmin && !chargementRegles && !erreurRegles && banquesSansRegle.length > 0) {
      <button pButton type="button" label="Ajouter une règle" icon="pi pi-plus" class="p-button-outlined p-button-sm" (click)="ouvrirCreation()"></button>
    }
  </div>
  <p class="pg-section__desc">
    Une règle par banque : la commission est calculée au prorata des jours (montant × taux × jours ÷ diviseur) et ne descend
    jamais sous le montant minimum. Sans règle, le calcul des commissions de la banque s’arrête avec un message explicite.
  </p>
  <div class="pg-table">
    <p-table [value]="erreurRegles ? [] : regles" [loading]="chargementRegles" [showLoader]="false" dataKey="id"
             styleClass="p-datatable-sm" [rowHover]="true">
      <ng-template pTemplate="header">
        <tr>
          <th scope="col">Banque</th>
          <th scope="col" class="text-right">Montant minimum (MAD)</th>
          <th scope="col" class="text-right">Diviseur du prorata</th>
          @if (estAdmin) { <th scope="col" class="text-center" style="width: 7rem">Actions</th> }
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-regle>
        <tr>
          <td class="text-900 font-medium">{{ regle.banqueNom }}</td>
          <td class="text-right montant">{{ regle.montantMinimum | number:'1.2-2' }}</td>
          <td class="text-right montant">{{ regle.diviseur | number:'1.0-2' }}</td>
          @if (estAdmin) {
            <td>
              <div class="flex align-items-center justify-content-center gap-1">
                <button pButton type="button" icon="pi pi-pencil" [rounded]="true" [text]="true" severity="secondary"
                        pTooltip="Modifier" tooltipPosition="top" [attr.aria-label]="'Modifier la règle de ' + regle.banqueNom"
                        (click)="ouvrirModification(regle)"></button>
                <button pButton type="button" icon="pi pi-trash" [rounded]="true" [text]="true" severity="danger"
                        pTooltip="Supprimer" tooltipPosition="top" [attr.aria-label]="'Supprimer la règle de ' + regle.banqueNom"
                        (click)="confirmerSuppression(regle)"></button>
              </div>
            </td>
          }
        </tr>
      </ng-template>
      <ng-template pTemplate="loadingbody">
        <tr><td [attr.colspan]="colonnes" class="text-center p-4 text-500 text-sm">
          <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des règles…</td></tr>
      </ng-template>
      <ng-template pTemplate="emptymessage">
        <tr><td [attr.colspan]="colonnes">
          @if (erreurRegles) {
            <div class="flex flex-column align-items-center gap-2 py-4" role="alert">
              <span class="text-700 text-sm">Les règles n’ont pas pu être chargées.</span>
              <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="chargerRegles()"></button>
            </div>
          } @else {
            <div class="flex flex-column align-items-center gap-1 py-4 text-center">
              <span class="text-700 text-sm font-medium">Aucune règle de commission</span>
              <span class="text-500 text-sm">{{ estAdmin ? 'Ajoutez une règle par banque pour générer les commissions sur cautions.' : 'L’administrateur système ajoute une règle par banque.' }}</span>
            </div>
          }
        </td></tr>
      </ng-template>
    </p-table>
  </div>
  @if (!estAdmin) { <p class="pg-section__readonly">Lecture seule : modifiable par l’administrateur système.</p> }
</section>

<p-dialog [(visible)]="dialogueVisible" [header]="regleEnCours ? 'Modifier la règle de ' + regleEnCours.banqueNom : 'Ajouter une règle'"
          [modal]="true" [draggable]="false" styleClass="pg-dialog" [style]="{ width: '28rem' }" [breakpoints]="{ '640px': '95vw' }">
  <form [formGroup]="regleForm" (ngSubmit)="enregistrerRegle()" class="flex flex-column gap-3">
    @if (!regleEnCours) {
      <div class="flex flex-column gap-1">
        <label for="regle-banque" class="text-sm font-medium text-700">Banque <span class="text-red-500">*</span></label>
        <p-dropdown inputId="regle-banque" formControlName="banqueId" [options]="banquesSansRegle" optionLabel="nom" optionValue="id"
                    placeholder="Choisir une banque" [filter]="true" filterBy="nom" appendTo="body" styleClass="w-full"></p-dropdown>
        <small class="text-color-secondary">Seules les banques sans règle sont proposées.</small>
      </div>
    }
    <div class="flex flex-column gap-1">
      <label for="regle-minimum" class="text-sm font-medium text-700">Montant minimum (MAD) <span class="text-red-500">*</span></label>
      <p-inputNumber inputId="regle-minimum" formControlName="montantMinimum" mode="decimal" locale="fr-FR"
                     [min]="0" [minFractionDigits]="2" [maxFractionDigits]="2" styleClass="w-full"></p-inputNumber>
      <small class="text-color-secondary">S’applique quand le prorata donne un montant inférieur.</small>
    </div>
    <div class="flex flex-column gap-1">
      <label for="regle-diviseur" class="text-sm font-medium text-700">Diviseur du prorata journalier <span class="text-red-500">*</span></label>
      <p-inputNumber inputId="regle-diviseur" formControlName="diviseur" mode="decimal" locale="fr-FR"
                     [min]="0.01" [maxFractionDigits]="2" styleClass="w-full"></p-inputNumber>
      <small class="text-color-secondary">Base bancaire habituelle : 36 000.</small>
    </div>
  </form>
  <ng-template pTemplate="footer">
    <button pButton type="button" label="Annuler" class="p-button-text p-button-secondary" (click)="dialogueVisible = false"></button>
    <button pButton type="button" label="Enregistrer" icon="pi pi-check" [loading]="enregistrementRegle"
            [disabled]="regleForm.invalid || enregistrementRegle" (click)="enregistrerRegle()"></button>
  </ng-template>
</p-dialog>`
})
export class OngletCommissionsCautionComponent implements OnInit {

  private readonly parametres = inject(ParametresCautionService);
  private readonly reglesService = inject(CautionCommissionConfigService);
  private readonly banqueService = inject(BanqueService);
  private readonly messageService = inject(MessageService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly fb = inject(FormBuilder);

  readonly estAdmin = inject(AuthService).isSystemAdmin();

  readonly tvaForm = this.fb.group({
    tauxTvaCommission: this.fb.control<number | null>(null, [Validators.required, Validators.min(0), Validators.max(100)]),
  });
  readonly regleForm = this.fb.group({
    banqueId: this.fb.control<number | null>(null, Validators.required),
    montantMinimum: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)]),
    diviseur: this.fb.control<number | null>(36000, [Validators.required, Validators.min(0.01)]),
  });

  tauxTva = 0;
  chargementTva = false;
  erreurTva = false;
  enregistrementTva = false;

  regles: CautionCommissionConfigResponse[] = [];
  private banques: BanqueResponse[] = [];
  chargementRegles = false;
  erreurRegles = false;

  dialogueVisible = false;
  regleEnCours: CautionCommissionConfigResponse | null = null;
  enregistrementRegle = false;

  get colonnes(): number {
    return this.estAdmin ? 4 : 3;
  }

  /** Banques sans règle : seules proposées à l'ajout (une règle par banque, unicité vérifiée par le serveur). */
  get banquesSansRegle(): BanqueResponse[] {
    const avecRegle = new Set(this.regles.map(r => r.banqueId));
    return this.banques.filter(b => !avecRegle.has(b.id));
  }

  ngOnInit(): void {
    this.chargerTva();
    this.chargerRegles();
    if (this.estAdmin) {
      this.banqueService.getAllBanques({}, 0, 1000).subscribe(page => this.banques = page.content);
    }
  }

  chargerTva(): void {
    this.chargementTva = true;
    this.erreurTva = false;
    this.parametres.getParametres().pipe(finalize(() => this.chargementTva = false)).subscribe({
      next: p => this.afficherTva(p.tauxTvaCommission),
      error: () => this.erreurTva = true,
    });
  }

  chargerRegles(): void {
    this.chargementRegles = true;
    this.erreurRegles = false;
    this.reglesService.findAll({}, 0, 1000, 'banque.nom,asc').pipe(finalize(() => this.chargementRegles = false)).subscribe({
      next: page => this.regles = page.content,
      error: () => this.erreurRegles = true,
    });
  }

  enregistrerTva(): void {
    this.tvaForm.markAllAsTouched();
    if (this.tvaForm.invalid) return;
    this.enregistrementTva = true;
    this.parametres.modifierTauxTva({ tauxTvaCommission: Number(this.tvaForm.getRawValue().tauxTvaCommission) })
      .pipe(finalize(() => this.enregistrementTva = false))
      .subscribe(p => {
        this.afficherTva(p.tauxTvaCommission);
        this.messageService.add({ severity: 'success', summary: 'Succès',
          detail: `Taux de TVA enregistré : ${p.tauxTvaCommission.toLocaleString('fr-FR')} %. Il s’applique aux prochaines commissions.` });
      });
  }

  ouvrirCreation(): void {
    this.regleEnCours = null;
    this.regleForm.reset({ banqueId: null, montantMinimum: null, diviseur: 36000 });
    this.regleForm.controls.banqueId.enable();
    this.dialogueVisible = true;
  }

  ouvrirModification(regle: CautionCommissionConfigResponse): void {
    this.regleEnCours = regle;
    this.regleForm.reset({ banqueId: regle.banqueId, montantMinimum: regle.montantMinimum, diviseur: regle.diviseur });
    this.dialogueVisible = true;
  }

  enregistrerRegle(): void {
    if (this.regleForm.invalid || this.enregistrementRegle) return;
    const saisie = this.regleForm.getRawValue();
    const dto = { banqueId: saisie.banqueId!, montantMinimum: saisie.montantMinimum!, diviseur: saisie.diviseur! };
    this.enregistrementRegle = true;
    (this.regleEnCours ? this.reglesService.update(this.regleEnCours.id, dto) : this.reglesService.create(dto))
      .pipe(finalize(() => this.enregistrementRegle = false))
      .subscribe(() => {
        this.dialogueVisible = false;
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Règle de commission enregistrée.' });
        this.chargerRegles();
      });
  }

  confirmerSuppression(regle: CautionCommissionConfigResponse): void {
    this.confirmation.confirm({
      header: 'Supprimer la règle',
      message: `Supprimer la règle de ${regle.banqueNom} ? Tant qu’une nouvelle règle n’est pas ajoutée, le calcul des commissions de cette banque s’arrêtera avec un message explicite.`,
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Supprimer',
      rejectLabel: 'Annuler',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.reglesService.delete(regle.id).subscribe(() => {
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: `Règle de ${regle.banqueNom} supprimée.` });
        this.chargerRegles();
      }),
    });
  }

  private afficherTva(taux: number): void {
    this.tauxTva = taux;
    this.tvaForm.reset({ tauxTvaCommission: taux });
  }
}
