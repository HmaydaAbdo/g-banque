import { Component, DestroyRef, ElementRef, QueryList, ViewChildren, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ToastModule } from 'primeng/toast';
import { MenuItem, MessageService } from 'primeng/api';

import { OngletDelaiCautionComponent } from './onglet-delai-caution.component';
import { OngletCommissionsCautionComponent } from './onglet-commissions-caution.component';
import { OngletCourrierCautionComponent } from './onglet-courrier-caution.component';
import { ModelesStandardsListComponent } from '../../../demandesCaution/views/modeles-standards-list/modeles-standards-list.component';

export type OngletParametres = 'delai' | 'commissions' | 'courrier' | 'modeles';

export const ONGLETS_PARAMETRES: { id: OngletParametres; libelle: string }[] = [
  { id: 'delai', libelle: 'Délai et jours fériés' },
  { id: 'commissions', libelle: 'Commissions' },
  { id: 'courrier', libelle: 'Courrier aux banques' },
  { id: 'modeles', libelle: 'Modèles standards' },
];

/**
 * Paramètres du domaine Caution (GBAN-80, 82, 83, 89), en quatre onglets dont l'onglet affiché vit dans l'adresse
 * (`?onglet=`) : délai et jours fériés, commissions, courrier aux banques, modèles standards.
 * Visible de Finance et de Marchés ; chaque onglet dit qui peut le modifier.
 */
@Component({
  selector: 'app-parametres-caution',
  standalone: true,
  imports: [BreadcrumbModule, ToastModule, OngletDelaiCautionComponent, OngletCommissionsCautionComponent,
    OngletCourrierCautionComponent, ModelesStandardsListComponent],
  providers: [MessageService],
  template: `
<p-toast position="center"></p-toast>

<div class="flex flex-column w-full h-full overflow-y-auto gap-3 p-3 pb-6">
  <div class="pg-header">
    <div class="pg-header__left">
      <h2 class="pg-header__title">Paramètres des cautions</h2>
      <p-breadcrumb [model]="items" styleClass="border-none p-0"
                    [style]="{'background':'transparent','padding':'0','font-size':'var(--text-breadcrumb)'}"></p-breadcrumb>
    </div>
  </div>

  <div class="pg-tabs" role="tablist" aria-label="Paramètres des cautions" (keydown)="clavier($event)">
    @for (o of onglets; track o.id) {
      <button #ongletBouton type="button" class="pg-tab" role="tab" [id]="'onglet-' + o.id"
              [attr.aria-selected]="o.id === onglet" [attr.aria-controls]="'panneau-' + o.id"
              [attr.tabindex]="o.id === onglet ? 0 : -1" (click)="choisir(o.id)">{{ o.libelle }}</button>
    }
  </div>

  <div class="flex flex-column gap-3" role="tabpanel" [id]="'panneau-' + onglet" [attr.aria-labelledby]="'onglet-' + onglet">
    @switch (onglet) {
      @case ('commissions') { <app-onglet-commissions-caution></app-onglet-commissions-caution> }
      @case ('courrier') { <app-onglet-courrier-caution></app-onglet-courrier-caution> }
      @case ('modeles') { <app-modeles-standards-list></app-modeles-standards-list> }
      @default { <app-onglet-delai-caution></app-onglet-delai-caution> }
    }
  </div>
</div>`
})
export class ParametresCautionComponent {

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  @ViewChildren('ongletBouton') private boutons!: QueryList<ElementRef<HTMLButtonElement>>;

  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { label: 'Les Cautions' },
    { label: 'Paramètres' }
  ];
  readonly onglets = ONGLETS_PARAMETRES;
  onglet: OngletParametres = 'delai';

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe(params => {
      const demande = params.get('onglet');
      this.onglet = this.onglets.some(o => o.id === demande) ? demande as OngletParametres : 'delai';
    });
  }

  choisir(onglet: OngletParametres): void {
    if (onglet === this.onglet) return;
    this.router.navigate([], { relativeTo: this.route, queryParams: { onglet }, queryParamsHandling: 'merge' });
  }

  /** Flèches gauche / droite, Début et Fin : passage d'un onglet à l'autre (motif ARIA des onglets). */
  clavier(event: KeyboardEvent): void {
    const index = this.onglets.findIndex(o => o.id === this.onglet);
    const cible = {
      ArrowRight: (index + 1) % this.onglets.length,
      ArrowLeft: (index - 1 + this.onglets.length) % this.onglets.length,
      Home: 0,
      End: this.onglets.length - 1,
    }[event.key];
    if (cible === undefined) return;
    event.preventDefault();
    this.choisir(this.onglets[cible].id);
    this.boutons.get(cible)?.nativeElement.focus();
  }
}
