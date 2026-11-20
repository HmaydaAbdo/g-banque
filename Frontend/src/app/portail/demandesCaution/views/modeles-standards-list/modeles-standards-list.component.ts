import { DatePipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { AuthService } from '../../../../auth/services/auth.service';
import { ModeleStandardCautionDto } from '../../dtos/modele-standard-caution.dto';
import { ModeleStandardCautionService } from '../../services/modele-standard-caution.service';

/** Liste des modèles standards de caution (un par banque) : ajout, modification, téléchargement, suppression. */
@Component({
  selector: 'app-modeles-standards-list',
  standalone: true,
  imports: [RouterLink, DatePipe, ConfirmDialogModule],
  providers: [ConfirmationService],
  template: `
    <p-confirmDialog></p-confirmDialog>
    <main class="page">
      <header class="heading">
        <div>
          <p class="eyebrow">CAUTIONS · MODÈLES</p>
          <h1>Modèles standards de caution</h1>
          <p>Un modèle standard par banque, fourni par la banque et consultable par Marchés et Finance.</p>
        </div>
        <a class="primary" routerLink="nouveau"><i class="pi pi-plus" aria-hidden="true"></i> Ajouter un modèle</a>
      </header>
      <section class="panel">
        @if (loading) {
          <p role="status">Chargement des modèles…</p>
        } @else if (!modeles.length) {
          <div class="empty"><strong>Aucun modèle standard enregistré</strong><span>Utilisez « Ajouter un modèle » pour enregistrer le premier.</span></div>
        } @else {
          <div class="table-wrap">
            <table>
              <thead><tr><th>Banque</th><th>Fichier</th><th>Enregistré le</th><th>Actions</th></tr></thead>
              <tbody>
                @for (modele of modeles; track modele.id) {
                  <tr>
                    <td><strong>{{ modele.banqueNom }}</strong></td>
                    <td>{{ modele.nomFichier }}</td>
                    <td>{{ modele.createdAt | date:'dd/MM/yyyy' }}</td>
                    <td class="actions">
                      <button type="button" (click)="telecharger(modele)" title="Télécharger le fichier"><i class="pi pi-download" aria-hidden="true"></i> Télécharger</button>
                      <a [routerLink]="['modifier', modele.id]" title="Modifier le modèle"><i class="pi pi-pencil" aria-hidden="true"></i> Modifier</a>
                      @if (isSystemAdmin) {
                        <button type="button" class="danger" (click)="supprimer(modele)" title="Supprimer définitivement"><i class="pi pi-trash" aria-hidden="true"></i> Supprimer</button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    </main>
  `,
  styles: [`
    :host{display:block;height:100%;overflow:auto}
    .page{max-width:1200px;margin:auto;padding:var(--space-6,1.5rem);display:grid;gap:var(--space-5,1.25rem);color:var(--text-color)}
    .heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}
    .eyebrow{font-size:.75rem;letter-spacing:.08em;font-weight:700;color:var(--text-color-secondary);margin:0 0 .4rem}
    .heading h1{margin:0;font-size:1.7rem}.heading p{color:var(--text-color-secondary)}
    .primary{display:inline-flex;gap:.5rem;align-items:center;background:var(--primary-color);color:var(--primary-color-text);text-decoration:none;padding:.75rem 1rem;border-radius:var(--border-radius);font-weight:700}
    .panel{background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1.25rem}
    .table-wrap{overflow:auto}table{width:100%;border-collapse:collapse}
    th,td{text-align:left;padding:.85rem .65rem;border-bottom:1px solid var(--surface-border);white-space:nowrap}
    th{font-size:.8rem;color:var(--text-color-secondary)}
    .actions{display:flex;gap:1rem;align-items:center}
    .actions a,.actions button{display:inline-flex;gap:.35rem;align-items:center;text-decoration:none;border:0;background:transparent;color:var(--primary-color);font:inherit;cursor:pointer;padding:0}
    .actions .danger{color:var(--red-600)}
    .empty{display:grid;gap:.4rem;padding:2rem;text-align:center;color:var(--text-color-secondary)}
    @media(max-width:700px){.page{padding:1rem}.heading{align-items:flex-start;flex-direction:column}.primary{width:100%;justify-content:center}}
  `],
})
export class ModelesStandardsListComponent implements OnInit {
  private readonly modeleService = inject(ModeleStandardCautionService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  readonly isSystemAdmin = inject(AuthService).isSystemAdmin();

  modeles: ModeleStandardCautionDto[] = [];
  loading = true;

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
      icon: 'pi pi-trash',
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

  private charger(): void {
    this.loading = true;
    this.modeleService.lister().subscribe({
      next: modeles => { this.modeles = modeles; this.loading = false; },
      error: () => { this.loading = false; },
    });
  }
}
