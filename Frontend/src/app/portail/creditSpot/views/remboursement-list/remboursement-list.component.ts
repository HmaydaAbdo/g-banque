import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, ViewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { InputTextModule } from 'primeng/inputtext';
import { RippleModule } from 'primeng/ripple';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';

import { AuthService } from '../../../../auth/services/auth.service';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { toLocalDateString } from '../../../global/types/date.utils';
import {
  RemboursementCreditSpotResponseDto,
  RemboursementCreditSpotSearchDto,
  StatutRemboursementCreditSpot,
} from '../../dtos/remboursement-credit-spot.dtos';
import { RemboursementCreditSpotService } from '../../service/remboursement-credit-spot.service';
import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { REMBOURSEMENT_CREDIT_SPOT_COLONNES_EXPORT } from '../../dtos/remboursement-credit-spot-colonnes-export';

/** Valeur d'un calendrier à plage : [début, fin] ; la fin reste nulle tant que la seconde date n'est pas choisie. */
type Plage = (Date | null)[] | null;

@Component({
  selector: 'app-remboursement-list',
  standalone: true,
  imports: [
    ExportListeComponent,
    ReactiveFormsModule, TableModule, DropdownModule, ButtonModule, RippleModule, BreadcrumbModule,
    ConfirmDialogModule, ToastModule, TooltipModule, RouterLink, PrimeTemplate, DatePipe, DecimalPipe,
    NgClass, TagModule, CalendarModule, InputNumberModule, InputTextModule,
  ],
  templateUrl: './remboursement-list.component.html',
  styles: [`
    /* Tableau allégé : seules les lignes horizontales séparent (style de la liste des agios). */
    :host ::ng-deep .remboursement-table .p-datatable-thead > tr > th,
    :host ::ng-deep .remboursement-table .p-datatable-tbody > tr > td { border-width: 0 0 1px 0; }
    :host ::ng-deep .remboursement-table .p-datatable-tbody > tr:hover > td { background: var(--color-surface-2); }

    /* Montants : alignés à droite, chiffres de largeur fixe. */
    :host ::ng-deep .remboursement-table .p-datatable-thead > tr > th.remboursement-num,
    :host ::ng-deep .remboursement-table .p-datatable-tbody > tr > td.remboursement-num {
      text-align: right !important; font-variant-numeric: tabular-nums;
    }
    :host ::ng-deep .remboursement-table .p-datatable-thead > tr > th.remboursement-num .p-column-header-content { justify-content: flex-end; }

    /* Observation : texte tronqué, le texte complet est dans l'infobulle. */
    .remboursement-observation { display: block; max-width: 9rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  `],
  providers: [MessageService, ConfirmationService],
})
export class RemboursementListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  private readonly service = inject(RemboursementCreditSpotService);
  private readonly banqueService = inject(BanqueService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  remboursements: RemboursementCreditSpotResponseDto[] = [];
  totalRecords = 0;
  loading = true;

  readonly statutOptions: { label: string; value: StatutRemboursementCreditSpot }[] = [
    { label: 'Prévu', value: 'PREVU' },
    { label: 'Payé', value: 'PAYE' },
  ];

  filterForm = this.fb.group({
    banque: [null as BanqueResponse | null],
    libelle: [''],
    observation: [''],
    statut: [null as StatutRemboursementCreditSpot | null],
    montantMin: [null as number | null],
    montantMax: [null as number | null],
    dateEmission: this.fb.control<Plage>(null),
    dateOperation: this.fb.control<Plage>(null),
    dateValeur: this.fb.control<Plage>(null),
  });

  banques: BanqueResponse[] = [];
  banquesLoading = false;

  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-money-bill', route: '/portail/credits-spot', label: 'Crédit spot' },
    { icon: 'pi pi-replay', route: '/portail/credits-spot/remboursements', label: 'Remboursements' },
  ];


  ngOnInit(): void {
    // La saisie dans un filtre relance la recherche une fois la frappe terminée.
    this.filterForm.valueChanges.pipe(debounceTime(350), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.applyFilters());
  }

  criteres(): RemboursementCreditSpotSearchDto {
    const f = this.filterForm.getRawValue();
    const texte = (v: string | null) => (v && v.trim() ? v.trim() : undefined);
    const plage = (p: Plage): { debut?: string; fin?: string } => ({
      debut: toLocalDateString(p?.[0] ?? null),
      fin: toLocalDateString(p?.[1] ?? null),
    });
    const emission = plage(f.dateEmission);
    const operation = plage(f.dateOperation);
    const valeur = plage(f.dateValeur);
    return {
      banqueId: f.banque?.id,
      libelle: texte(f.libelle),
      observation: texte(f.observation),
      statut: f.statut ?? undefined,
      montantMin: f.montantMin ?? undefined,
      montantMax: f.montantMax ?? undefined,
      dateEmissionDebut: emission.debut, dateEmissionFin: emission.fin,
      dateOperationDebut: operation.debut, dateOperationFin: operation.fin,
      dateValeurDebut: valeur.debut, dateValeurFin: valeur.fin,
    };
  }

  loadRemboursements(event: TableLazyLoadEvent): void {
    this.loading = true;
    const size = event.rows ?? 10;
    const page = event.first ? event.first / size : 0;
    const sortField = (event.sortField as string) ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';

    this.service.rechercher(this.criteres(), page, size, `${sortField},${sortOrder}`).subscribe({
      next: res => {
        this.remboursements = res.content;
        this.totalRecords = res.page.totalElements;
        this.loading = false;
      },
      error: () => { this.loading = false; },
    });
  }

  loadBanquesLazy(event: any): void {
    this.banquesLoading = true;
    const size = event.rows ?? 10;
    const page = Math.floor((event.first ?? 0) / size);
    this.banqueService.getAllBanques({}, page, size, 'nom,asc').subscribe({
      next: res => { this.banques = res.content; this.banquesLoading = false; },
      error: () => { this.banquesLoading = false; },
    });
  }

  applyFilters(): void {
    if (this.table) {
      setTimeout(() => this.table.reset(), 0);
    }
  }

  /** Un filtre est renseigné : le bouton de réinitialisation n'apparaît que dans ce cas. */
  get hasActiveFilter(): boolean {
    const c = this.criteres();
    return Object.values(c).some(v => v !== undefined);
  }

  clearFilters(): void {
    this.filterForm.reset({ libelle: '', observation: '' });
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = REMBOURSEMENT_CREDIT_SPOT_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'remboursements_credit_spot';

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.service.exporter(format, this.criteres(), colonnes);

  /** Une action inutilisable n'est pas affichée : un remboursement payé se corrige depuis sa transaction. */
  peutModifier(d: RemboursementCreditSpotResponseDto): boolean {
    return d.statut === 'PREVU';
  }

  peutSupprimer(d: RemboursementCreditSpotResponseDto): boolean {
    return d.statut === 'PREVU' && this.authService.isSystemAdmin();
  }

  ajouter(): void {
    this.router.navigate(['/portail/credits-spot/remboursements/new']);
  }

  supprimer(d: RemboursementCreditSpotResponseDto): void {
    this.confirmationService.confirm({
      message: `Supprimer définitivement ce remboursement de ${d.banqueNom} ?`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.service.supprimer(d.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Remboursement supprimé.' });
            this.recharger();
          },
          error: () => this.recharger(),
        });
      },
    });
  }

  private recharger(): void {
    this.loadRemboursements(this.table.createLazyLoadMetadata());
  }
}
