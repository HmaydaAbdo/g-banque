import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { Component, inject, ViewChild } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DropdownModule } from 'primeng/dropdown';
import { MenuModule } from 'primeng/menu';
import { RippleModule } from 'primeng/ripple';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';

import { AuthService } from '../../../../auth/services/auth.service';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { toLocalDateString } from '../../../global/types/date.utils';
import { ENCOURS_DATE_MINIMALE } from '../../../global/utils/encours-date-minimale';
import {
  ConsultationEncours, CreditSpotResponseDto, CreditSpotSearchDto, StatutCreditSpot,
} from '../../dtos/credit-spot.dtos';
import { CreditSpotService } from '../../service/credit-spot.service';

@Component({
  selector: 'app-credit-spot-list',
  standalone: true,
  imports: [
    ReactiveFormsModule, TableModule, DropdownModule, ButtonModule, RippleModule, BreadcrumbModule,
    ConfirmDialogModule, ToastModule, TooltipModule, RouterLink, PrimeTemplate, DatePipe, DecimalPipe,
    NgClass, TagModule, MenuModule, CalendarModule,
  ],
  templateUrl: './credit-spot-list.component.html',
  styles: [`
    /* Tableau allégé : seules les lignes horizontales séparent (style de la liste des agios). */
    :host ::ng-deep .credit-table .p-datatable-thead > tr > th,
    :host ::ng-deep .credit-table .p-datatable-tbody > tr > td { border-width: 0 0 1px 0; }
    :host ::ng-deep .credit-table .p-datatable-tbody > tr:hover > td { background: var(--color-surface-2); }

    /* Montants : alignés à droite, chiffres de largeur fixe. */
    :host ::ng-deep .credit-table .p-datatable-thead > tr > th.credit-num,
    :host ::ng-deep .credit-table .p-datatable-tbody > tr > td.credit-num {
      text-align: right !important; font-variant-numeric: tabular-nums;
    }
    :host ::ng-deep .credit-table .p-datatable-thead > tr > th.credit-num .p-column-header-content { justify-content: flex-end; }

    /* Disponible négatif : le plafond est dépassé à la date consultée. */
    .credit-depassement { color: var(--color-danger); font-weight: 600; }
  `],
  providers: [MessageService, ConfirmationService],
})
export class CreditSpotListComponent {
  @ViewChild('dt') table!: Table;

  private readonly service = inject(CreditSpotService);
  private readonly banqueService = inject(BanqueService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);

  credits: CreditSpotResponseDto[] = [];
  totalRecords = 0;
  loading = true;
  exporting = false;

  readonly statutOptions: { label: string; value: StatutCreditSpot }[] = [
    { label: 'Actif', value: 'ACTIF' },
    { label: 'Archivé', value: 'ARCHIVE' },
  ];

  /** Vue des opérations comptées dans l'encours (même choix que les lignes fonctionnelles). */
  readonly vueOptions: { label: string; value: boolean }[] = [
    { label: 'Prévisionnel (Payé + Prévu)', value: false },
    { label: 'Payé uniquement', value: true },
  ];

  readonly today = new Date();
  readonly dateMinimale = ENCOURS_DATE_MINIMALE;

  /** Les crédits actifs sont affichés par défaut. */
  private static readonly STATUT_PAR_DEFAUT: StatutCreditSpot = 'ACTIF';

  filterForm = this.fb.group({
    banque: [null as BanqueResponse | null],
    statut: [CreditSpotListComponent.STATUT_PAR_DEFAUT as StatutCreditSpot | null],
    /** Date de l'encours : vide = aujourd'hui. */
    dateReference: [null as Date | null],
    payeSeulement: [false],
  });

  banques: BanqueResponse[] = [];
  banquesLoading = false;

  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-money-bill', route: '/portail/credits-spot', label: 'Crédit spot' },
  ];

  /** Menu du bouton « Exporter ». */
  readonly exportItems: MenuItem[] = [
    { label: 'PDF', icon: 'pi pi-file-pdf', command: () => this.exporter('pdf') },
    { label: 'Excel', icon: 'pi pi-file-excel', command: () => this.exporter('excel') },
  ];

  private criteres(): CreditSpotSearchDto {
    const { banque, statut } = this.filterForm.getRawValue();
    return { banqueId: banque?.id, statut: statut ?? undefined };
  }

  /** Date et vue de l'encours : reprises par l'export et par l'écran de détail. */
  consultation(): ConsultationEncours {
    const { dateReference, payeSeulement } = this.filterForm.getRawValue();
    return { dateReference: toLocalDateString(dateReference) ?? null, payeSeulement: !!payeSeulement };
  }

  loadCredits(event: TableLazyLoadEvent): void {
    this.loading = true;
    const size = event.rows ?? 10;
    const page = event.first ? event.first / size : 0;
    const sortField = (event.sortField as string) ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';

    this.service.rechercher(this.criteres(), page, size, `${sortField},${sortOrder}`, this.consultation()).subscribe({
      next: res => {
        this.credits = res.content;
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

  /** Un filtre s'écarte de l'affichage par défaut : le bouton de réinitialisation n'apparaît que dans ce cas. */
  get hasActiveFilter(): boolean {
    const f = this.filterForm.value;
    return !!f.banque || f.statut !== CreditSpotListComponent.STATUT_PAR_DEFAUT || !!f.dateReference || !!f.payeSeulement;
  }

  clearFilters(): void {
    this.filterForm.reset({
      banque: null, statut: CreditSpotListComponent.STATUT_PAR_DEFAUT, dateReference: null, payeSeulement: false,
    });
    this.applyFilters();
  }

  exporter(format: 'pdf' | 'excel'): void {
    this.exporting = true;
    this.service.exporter(format, this.criteres(), this.consultation()).subscribe({
      next: (blob: Blob) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `credits_spot_${new Date().toISOString().slice(0, 10)}.${format === 'pdf' ? 'pdf' : 'xlsx'}`;
        a.click();
        URL.revokeObjectURL(url);
        this.exporting = false;
      },
      error: () => {
        this.messageService.add({ severity: 'error', summary: 'Erreur', detail: `Échec de l’export ${format === 'pdf' ? 'PDF' : 'Excel'}.` });
        this.exporting = false;
      },
    });
  }

  /** Une action inutilisable n'est pas affichée : un crédit archivé ne se modifie ni ne s'archive. */
  peutModifier(credit: CreditSpotResponseDto): boolean {
    return credit.statut === 'ACTIF';
  }

  peutArchiver(credit: CreditSpotResponseDto): boolean {
    return credit.statut === 'ACTIF';
  }

  isSystemAdmin(): boolean {
    return this.authService.isSystemAdmin();
  }

  ajouter(): void {
    this.router.navigate(['/portail/credits-spot/new']);
  }

  /** Ouvre le détail de l'encours à la date et dans la vue choisies dans la liste. */
  voirEncours(credit: CreditSpotResponseDto): void {
    const { dateReference, payeSeulement } = this.consultation();
    this.router.navigate(['/portail/credits-spot/encours', credit.id], {
      queryParams: { dateReference: dateReference ?? undefined, payeSeulement: payeSeulement || undefined },
    });
  }

  archiver(credit: CreditSpotResponseDto): void {
    this.confirmationService.confirm({
      message: `Archiver ce crédit de ${credit.banqueNom} ? L’archivage est définitif : le crédit ne pourra plus être modifié ni réactivé.`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.service.archiver(credit.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Crédit archivé.' });
            this.recharger();
          },
          error: () => this.recharger(),
        });
      },
    });
  }

  supprimer(credit: CreditSpotResponseDto): void {
    this.confirmationService.confirm({
      message: `Supprimer définitivement ce crédit de ${credit.banqueNom} ?`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.service.supprimer(credit.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Crédit supprimé.' });
            this.recharger();
          },
          error: () => this.recharger(),
        });
      },
    });
  }

  private recharger(): void {
    this.loadCredits(this.table.createLazyLoadMetadata());
  }
}
