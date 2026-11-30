import { Component, OnInit, inject } from '@angular/core';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputNumberModule } from 'primeng/inputnumber';
import { SkeletonModule } from 'primeng/skeleton';
import { MessageService } from 'primeng/api';
import { finalize } from 'rxjs/operators';

import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { JoursFeriesCautionComponent } from './jours-feries-caution.component';

/**
 * Onglet « Délai et jours fériés » (GBAN-80, 82, 89) : délai en jours ouvrés entre la date souhaitée de réception et
 * la date d'ouverture, puis le calendrier des jours non ouvrés. Modifiable par l'administrateur système.
 */
@Component({
  selector: 'app-onglet-delai-caution',
  standalone: true,
  imports: [ReactiveFormsModule, ButtonModule, InputNumberModule, SkeletonModule, JoursFeriesCautionComponent],
  styles: [`
    :host { display: contents; }
    .delai-valeur { font-variant-numeric: tabular-nums; }
  `],
  template: `
<section class="pg-section" aria-labelledby="titre-delai">
  <div class="pg-section__head">
    <h3 id="titre-delai" class="pg-section__title">Délai avant l’ouverture</h3>
  </div>
  <p class="pg-section__desc">
    La date souhaitée proposée pour une demande est la date d’ouverture moins ce nombre de jours ouvrés (samedis, dimanches
    et jours fériés exclus). Si cette date est déjà passée, l’application propose le prochain jour ouvré et signale la demande
    comme urgente. La date reste modifiable dans chaque demande.
  </p>

  @if (loading) {
    <p-skeleton width="14rem" height="2.5rem" aria-label="Chargement du délai"></p-skeleton>
  } @else if (erreur) {
    <div class="flex align-items-center gap-3 flex-wrap" role="alert">
      <span class="text-sm text-700">Le délai n’a pas pu être chargé.</span>
      <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="charger()"></button>
    </div>
  } @else if (estAdmin) {
    <form [formGroup]="form" (ngSubmit)="enregistrer()" class="flex align-items-end gap-3 flex-wrap">
      <div class="flex flex-column gap-1">
        <label for="delai" class="text-sm font-medium text-700">Nombre de jours ouvrés <span class="text-red-500">*</span></label>
        <p-inputNumber inputId="delai" formControlName="delaiJoursOuvres" [min]="1" [max]="30" [useGrouping]="false"
                       suffix=" jours ouvrés" [inputStyle]="{ width: '11rem' }" ariaDescribedBy="delai-aide"></p-inputNumber>
      </div>
      <button pButton type="submit" label="Enregistrer" icon="pi pi-check"
              [loading]="enregistrement" [disabled]="enregistrement"></button>
    </form>
    @if (form.controls.delaiJoursOuvres.invalid && form.controls.delaiJoursOuvres.touched) {
      <small class="p-error">Saisissez un nombre entier de 1 à 30.</small>
    } @else {
      <small id="delai-aide" class="text-color-secondary">
        Entre 1 et 30. Un changement vaut pour les demandes créées ensuite ; les dates souhaitées déjà saisies ne bougent pas.
      </small>
    }
  } @else {
    <p class="m-0"><span class="text-700">Délai en vigueur : </span><strong class="text-900 delai-valeur">{{ delai }} jours ouvrés</strong></p>
    <p class="pg-section__readonly">Lecture seule : modifiable par l’administrateur système.</p>
  }
</section>

<app-jours-feries-caution></app-jours-feries-caution>`
})
export class OngletDelaiCautionComponent implements OnInit {

  private readonly service = inject(ParametresCautionService);
  private readonly messageService = inject(MessageService);
  private readonly fb = inject(FormBuilder);

  readonly estAdmin = inject(AuthService).isSystemAdmin();
  readonly form = this.fb.group({
    delaiJoursOuvres: this.fb.control<number | null>(null, [Validators.required, Validators.min(1), Validators.max(30), Validators.pattern(/^\d+$/)]),
  });

  loading = false;
  erreur = false;
  enregistrement = false;
  delai = 0;

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.loading = true;
    this.erreur = false;
    this.service.getParametres().pipe(finalize(() => this.loading = false)).subscribe({
      next: parametres => this.afficher(parametres.delaiJoursOuvres),
      error: () => this.erreur = true,
    });
  }

  enregistrer(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.enregistrement = true;
    this.service.modifierDelai({ delaiJoursOuvres: Number(this.form.getRawValue().delaiJoursOuvres) })
      .pipe(finalize(() => this.enregistrement = false))
      .subscribe(parametres => {
        this.afficher(parametres.delaiJoursOuvres);
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: `Délai enregistré : ${parametres.delaiJoursOuvres} jours ouvrés.` });
      });
  }

  private afficher(delai: number): void {
    this.delai = delai;
    this.form.reset({ delaiJoursOuvres: delai });
  }
}
