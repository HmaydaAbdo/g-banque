import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { TagModule } from 'primeng/tag';
import { MessageService, MenuItem } from 'primeng/api';
import { ToastModule } from 'primeng/toast';
import { finalize } from 'rxjs/operators';

import { CourrierCautionConfigService } from '../../services/courrier-caution-config.service';
import { CourrierCautionConfigResponse } from '../../dtos/CourrierCautionConfig';

/** Format accepté : adresses séparées par une virgule ou un point-virgule (vide autorisé) — même règle que le serveur. */
export const ADRESSES_EMAIL = /^$|^[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+(\s*[,;]\s*[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+)*$/;

/** Valide la liste d'adresses sans tenir compte des espaces en début et en fin de saisie. */
const adressesValides: ValidatorFn = control => ADRESSES_EMAIL.test(String(control.value ?? '').trim()) ? null : { pattern: true };

/**
 * Administration du courrier de demande de caution : adresses mises en copie de chaque courrier envoyé à une banque
 * (secrétariat, agent Finance, agent Marchés). Les destinataires viennent de la fiche de chaque banque.
 */
@Component({
  selector: 'app-courrier-caution-config',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ButtonModule, InputTextModule, BreadcrumbModule, TagModule, ToastModule],
  providers: [MessageService],
  template: `
<p-toast position="center"></p-toast>

<div class="flex flex-column w-full h-full overflow-y-scroll gap-3 p-3 pb-6">
  <div class="pg-header">
    <div class="pg-header__left">
      <h2 class="pg-header__title">Courrier des demandes de caution</h2>
      <p-breadcrumb [model]="items" styleClass="border-none p-0"
                    [style]="{'background':'transparent','padding':'0','font-size':'var(--text-breadcrumb)'}"></p-breadcrumb>
    </div>
    @if (dateModification) {
      <div class="pg-header__actions">
        <p-tag icon="pi pi-clock" severity="secondary" [value]="'Dernière modification : ' + (dateModification | date:'dd/MM/yyyy HH:mm')"></p-tag>
      </div>
    }
  </div>

  @if (loading) {
    <div class="surface-card border-round-xl border-1 surface-border p-4 text-center text-500 text-sm" style="box-shadow:var(--shadow-sm)">
      <i class="pi pi-spin pi-spinner mr-2"></i>Chargement de la configuration…
    </div>
  } @else {
    <form [formGroup]="form" (ngSubmit)="onSubmit()" class="flex flex-column gap-4">
      <div class="surface-card border-round-xl border-1 surface-border p-3" style="box-shadow:var(--shadow-sm)">
        <h3 class="text-900 font-bold m-0 mb-3" style="font-size:var(--text-section)"><i class="pi pi-envelope mr-2 text-500"></i>Adresses en copie</h3>
        <div class="field mb-0">
          <label for="copies" class="block text-sm font-medium text-700 mb-1">Adresses mises en copie de chaque courrier</label>
          <input type="text" pInputText id="copies" formControlName="copies" class="w-full" placeholder="secretariat@staport.ma, finance@staport.ma, marches@staport.ma" />
          @if (f['copies'].invalid && f['copies'].touched) {
            <small class="p-error">Adresses invalides : séparez-les par une virgule ou un point-virgule.</small>
          }
          <small class="block text-color-secondary mt-1">
            Secrétariat, agent Finance et agent Marchés : ces adresses préremplissent le champ « En copie » à l'envoi d'un courrier à une banque et restent modifiables à chaque envoi.
            Les destinataires de la banque se renseignent sur la fiche de chaque compte bancaire.
          </small>
        </div>
      </div>
      <div class="flex justify-content-end">
        <button pButton type="submit" label="Enregistrer" icon="pi pi-check" [loading]="submitting" [disabled]="submitting"></button>
      </div>
    </form>
  }
</div>`
})
export class CourrierCautionConfigComponent implements OnInit {

  private readonly service = inject(CourrierCautionConfigService);
  private readonly messageService = inject(MessageService);
  private readonly fb = inject(FormBuilder);

  items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { label: 'Administration' },
    { label: 'Courrier des demandes de caution' }
  ];

  form: FormGroup = this.fb.group({ copies: ['', [Validators.maxLength(1000), adressesValides]] });
  loading = false;
  submitting = false;
  dateModification: string | null = null;

  ngOnInit(): void {
    this.loading = true;
    this.service.getConfig().pipe(finalize(() => this.loading = false)).subscribe(config => {
      this.dateModification = config.dateModification;
      this.form.setValue({ copies: config.copies ?? '' });
    });
  }

  onSubmit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.submitting = true;
    this.service.update({ copies: (this.form.value.copies ?? '').trim() }).pipe(finalize(() => this.submitting = false)).subscribe({
      next: (config: CourrierCautionConfigResponse) => {
        this.dateModification = config.dateModification;
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Configuration du courrier mise à jour.' });
      }
    });
  }

  get f() { return this.form.controls; }
}
