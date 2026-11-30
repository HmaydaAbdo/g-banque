import { DatePipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { finalize } from 'rxjs/operators';
import { AuthService } from '../../../../auth/services/auth.service';
import { ModeleStandardCautionDto } from '../../dtos/modele-standard-caution.dto';
import { ModeleStandardCautionService } from '../../services/modele-standard-caution.service';

/**
 * Modèles standards de caution (un par banque), onglet « Modèles standards » de « Les Cautions › Paramètres »
 * (GBAN-83) : ajout, modification et téléchargement par Finance et Marchés ; suppression par l'administrateur système.
 */
@Component({
  selector: 'app-modeles-standards-list',
  standalone: true,
  imports: [RouterLink, DatePipe, ButtonModule, ConfirmDialogModule, TableModule, TooltipModule],
  providers: [ConfirmationService],
  styles: [`
    :host { display: contents; }
    .date { font-variant-numeric: tabular-nums; white-space: nowrap; }
    .fichier { word-break: break-all; }
  `],
  template: `
<p-confirmDialog></p-confirmDialog>
<section class="pg-section" aria-labelledby="titre-modeles">
  <div class="pg-section__head">
    <h3 id="titre-modeles" class="pg-section__title">Modèles standards
      @if (!loading && !erreur) { <span class="pg-section__count">{{ modeles.length }}</span> }
    </h3>
    <a pButton routerLink="/portail/demandes-caution/modeles-standards/nouveau" label="Ajouter un modèle" icon="pi pi-plus"
       class="p-button-outlined p-button-sm no-underline"></a>
  </div>
  <p class="pg-section__desc">Un modèle par banque, fourni par la banque et consultable par Finance et Marchés.</p>
  <div class="pg-table">
    <p-table [value]="erreur ? [] : modeles" [loading]="loading" [showLoader]="false" dataKey="id" styleClass="p-datatable-sm" [rowHover]="true">
      <ng-template pTemplate="header">
        <tr>
          <th scope="col">Banque</th>
          <th scope="col">Fichier</th>
          <th scope="col">Enregistré le</th>
          <th scope="col" class="text-center" style="width: 9rem">Actions</th>
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-modele>
        <tr>
          <td class="text-900 font-medium white-space-nowrap">{{ modele.banqueNom }}</td>
          <td class="fichier">{{ modele.nomFichier }}</td>
          <td class="date">{{ modele.createdAt | date:'dd/MM/yyyy' }}</td>
          <td>
            <div class="flex align-items-center justify-content-center gap-1">
              <button pButton type="button" icon="pi pi-download" [rounded]="true" [text]="true" severity="secondary"
                      pTooltip="Télécharger" tooltipPosition="top" [attr.aria-label]="'Télécharger le modèle de ' + modele.banqueNom"
                      (click)="telecharger(modele)"></button>
              <a pButton [routerLink]="['/portail/demandes-caution/modeles-standards/modifier', modele.id]" icon="pi pi-pencil"
                 [rounded]="true" [text]="true" severity="secondary" pTooltip="Modifier" tooltipPosition="top"
                 [attr.aria-label]="'Modifier le modèle de ' + modele.banqueNom"></a>
              @if (isSystemAdmin) {
                <button pButton type="button" icon="pi pi-trash" [rounded]="true" [text]="true" severity="danger"
                        pTooltip="Supprimer" tooltipPosition="top" [attr.aria-label]="'Supprimer le modèle de ' + modele.banqueNom"
                        (click)="supprimer(modele)"></button>
              }
            </div>
          </td>
        </tr>
      </ng-template>
      <ng-template pTemplate="loadingbody">
        <tr><td colspan="4" class="text-center p-4 text-500 text-sm">
          <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des modèles…</td></tr>
      </ng-template>
      <ng-template pTemplate="emptymessage">
        <tr><td colspan="4">
          @if (erreur) {
            <div class="flex flex-column align-items-center gap-2 py-4" role="alert">
              <span class="text-700 text-sm">Les modèles standards n’ont pas pu être chargés.</span>
              <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="charger()"></button>
            </div>
          } @else {
            <div class="flex flex-column align-items-center gap-1 py-4 text-center">
              <span class="text-700 text-sm font-medium">Aucun modèle standard enregistré</span>
              <span class="text-500 text-sm">Utilisez « Ajouter un modèle » pour enregistrer le premier.</span>
            </div>
          }
        </td></tr>
      </ng-template>
    </p-table>
  </div>
</section>`,
})
export class ModelesStandardsListComponent implements OnInit {
  private readonly modeleService = inject(ModeleStandardCautionService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  readonly isSystemAdmin = inject(AuthService).isSystemAdmin();

  modeles: ModeleStandardCautionDto[] = [];
  loading = true;
  erreur = false;

  ngOnInit(): void {
    this.charger();
  }

  telecharger(modele: ModeleStandardCautionDto): void {
    this.modeleService.telecharger(modele.id).subscribe(blob => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = modele.nomFichier;
      link.click();
      URL.revokeObjectURL(url);
    });
  }

  supprimer(modele: ModeleStandardCautionDto): void {
    this.confirmationService.confirm({
      message: `Supprimer définitivement le modèle standard de ${modele.banqueNom} ? Cette action est irréversible.`,
      header: 'Confirmer la suppression',
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Supprimer',
      rejectLabel: 'Annuler',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.modeleService.supprimer(modele.id).subscribe({
        next: () => {
          this.messageService.add({ severity: 'success', summary: 'Supprimé', detail: `Modèle de ${modele.banqueNom} supprimé.` });
          this.charger();
        },
      }),
    });
  }

  charger(): void {
    this.loading = true;
    this.erreur = false;
    this.modeleService.lister().pipe(finalize(() => this.loading = false)).subscribe({
      next: modeles => this.modeles = modeles,
      error: () => this.erreur = true,
    });
  }
}
