import { Component, inject, OnInit, ViewChild } from '@angular/core';
import { AVERTISSEMENT_RETOUR_EN_COURS } from '../../../global/utils/bascule-statut.utils';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { DatePipe, DecimalPipe, NgClass, NgTemplateOutlet } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MenuModule } from 'primeng/menu';
import { DropdownModule } from 'primeng/dropdown';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';
import { Router, RouterLink } from '@angular/router';
import { TagModule } from 'primeng/tag';
import { ToolbarModule } from 'primeng/toolbar';
import { InputTextModule } from 'primeng/inputtext';
import { CalendarModule } from 'primeng/calendar';

import { AgiosService } from '../../service/agios.service';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { AgiosSearchDto } from '../../dtos/AgiosSearchDto';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { Status } from '../../../prefinancements/enums/Status';
import { PageResponse } from '../../../global/types/PageResponse';
import { AuthService } from '../../../../auth/services/auth.service';

@Component({
  selector: 'app-agios-list',
  standalone: true,
  imports: [
    ReactiveFormsModule,
    TableModule,
    DropdownModule,
    ButtonModule,
    RippleModule,
    BreadcrumbModule,
    ConfirmDialogModule,
    ToastModule,
    TooltipModule,
    RouterLink,
    PrimeTemplate,
    DatePipe,
    DecimalPipe,
    NgClass,
    NgTemplateOutlet,
    InputTextModule,
    TagModule,
    ToolbarModule,
    CalendarModule,
    MenuModule,
  ],
  templateUrl: './agios-list.component.html',
  styles: [`
    /* Libellé et observation : une ligne tronquée par « … », texte complet dans l'infobulle. */
    :host ::ng-deep .agios-table td.agios-texte { max-width: 12rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap !important; }

    /* Tableau allégé : seules les lignes horizontales séparent (les styles globaux dessinent toute la grille). */
    :host ::ng-deep .agios-table .p-datatable-thead > tr > th,
    :host ::ng-deep .agios-table .p-datatable-tbody > tr > td { border-width: 0 0 1px 0; }
    :host ::ng-deep .agios-table .p-datatable-tbody > tr:hover > td { background: var(--color-surface-2); }

    /* Montants : alignés à droite, chiffres de largeur fixe, pour comparer d'une ligne à l'autre. */
    :host ::ng-deep .agios-table .p-datatable-thead > tr > th.agios-num,
    :host ::ng-deep .agios-table .p-datatable-tbody > tr > td.agios-num {
      text-align: right !important; font-variant-numeric: tabular-nums;
    }
    :host ::ng-deep .agios-table .p-datatable-thead > tr > th.agios-num .p-column-header-content { justify-content: flex-end; }
  `],
  providers: [MessageService, ConfirmationService]
})
export class AgiosListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  private readonly agiosService       = inject(AgiosService);
  private readonly banqueService      = inject(BanqueService);
  private readonly messageService     = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly authService        = inject(AuthService);
  private readonly router             = inject(Router);

  private readonly fb = inject(FormBuilder);

  agios: AgiosResponseDto[] = [];
  totalRecords = 0;
  loading = true;
  exporting = false;
  recalculating = false;

  filterForm = this.fb.group({
    banque:  [null as BanqueResponse | null],
    status:  [null as Status | null],
    libelle: [null as string | null],
    dateEmissionDebut: [null as Date | null],
    dateEmissionFin: [null as Date | null],
    dateOperationDebut: [null as Date | null],
    dateOperationFin: [null as Date | null],
    dateValeurDebut: [null as Date | null],
    dateValeurFin: [null as Date | null],
  });

  /** Compléments dépliés sous leur agios principal, par id du principal. */
  complementsOuverts = new Map<number, AgiosResponseDto[]>();
  /** Affiche/masque le panneau de recherche par période (fermé par défaut). */
  showDatePanel = false;

  toggleDatePanel(): void {
    this.showDatePanel = !this.showDatePanel;
  }

  get activeDateFilterCount(): number {
    const v = this.filterForm.value;
    let count = 0;
    if (v.dateEmissionDebut || v.dateEmissionFin) count++;
    if (v.dateOperationDebut || v.dateOperationFin) count++;
    if (v.dateValeurDebut || v.dateValeurFin) count++;
    return count;
  }

  banques: BanqueResponse[] = [];
  banquesTotal = 0;
  banquesLoading = false;
  statusOptions: { label: string; value: Status | null }[] = [];

  items: MenuItem[] = [];

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', route: '/portail/agios', label: 'Agios' },
    ];
    this.loadStatusOptions();
  }

  loadAgios(event: TableLazyLoadEvent): void {
    this.loading = true;
    const page      = event.first ? event.first / (event.rows ?? 10) : 0;
    const size      = event.rows ?? 10;
    const sortField = event.sortField ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';

    const { banque, status, libelle, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    const searchCriteria: AgiosSearchDto = {
      banqueId: banque?.id,
      status:   status ?? undefined,
      libelle:  libelle ?? undefined,
      dateEmissionDebut: dateEmissionDebut ?? undefined,
      dateEmissionFin: dateEmissionFin ?? undefined,
      dateOperationDebut: dateOperationDebut ?? undefined,
      dateOperationFin: dateOperationFin ?? undefined,
      dateValeurDebut: dateValeurDebut ?? undefined,
      dateValeurFin: dateValeurFin ?? undefined,
    };

    this.agiosService.searchAgios(searchCriteria, page, size, `${sortField},${sortOrder}`)
      .subscribe({
        next: (res: PageResponse<AgiosResponseDto>) => {
          this.agios        = res.content;
          this.totalRecords = res.page.totalElements;
          this.loading      = false;
          this.actualiserComplementsOuverts();
        },
        error: () => { this.loading = false; }
      });
  }

  loadBanquesLazy(event: any): void {
    this.banquesLoading = true;
    const page = Math.floor((event.first ?? 0) / (event.rows ?? 10));
    const size = event.rows ?? 10;
    this.banqueService.getAllBanques({}, page, size, 'nom,asc').subscribe({
      next: res => {
        this.banques      = res.content;
        this.banquesTotal = res.page.totalElements;
        this.banquesLoading = false;
      },
      error: () => { this.banquesLoading = false; }
    });
  }

  loadStatusOptions(): void {
    this.statusOptions = Object.values(Status).map(s => ({ label: s, value: s }));
  }

  applyFilters(): void {
    if (this.table) {
      setTimeout(() => this.table.reset(), 0);
    }
  }

  clearFilters(): void {
    this.filterForm.reset();
    this.applyFilters();
  }

  exporter(format: 'pdf' | 'excel'): void {
    this.exporting = true;
    const { banque, status, libelle, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    const searchCriteria: AgiosSearchDto = {
      banqueId: banque?.id,
      status:   status ?? undefined,
      libelle:  libelle ?? undefined,
      dateEmissionDebut: dateEmissionDebut ?? undefined,
      dateEmissionFin: dateEmissionFin ?? undefined,
      dateOperationDebut: dateOperationDebut ?? undefined,
      dateOperationFin: dateOperationFin ?? undefined,
      dateValeurDebut: dateValeurDebut ?? undefined,
      dateValeurFin: dateValeurFin ?? undefined,
    };

    const export$ = format === 'pdf'
      ? this.agiosService.exportAgiosPdf(searchCriteria)
      : this.agiosService.exportAgiosExcel(searchCriteria);
    export$.subscribe({
      next: (blob: Blob) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `agios_${new Date().toISOString().slice(0, 10)}.${format === 'pdf' ? 'pdf' : 'xlsx'}`;
        a.click();
        URL.revokeObjectURL(url);
        this.exporting = false;
      },
      error: () => {
        this.messageService.add({ severity: 'error', summary: 'Erreur', detail: `Échec de l'export ${format === 'pdf' ? 'PDF' : 'Excel'}.` });
        this.exporting = false;
      }
    });
  }

  recalculer(): void {
    this.recalculating = true;
    this.agiosService.recalculer().subscribe({
      next: () => {
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Calcul des agios relancé.' });
        this.recalculating = false;
        this.loadAgios(this.table.createLazyLoadMetadata());
      },
      error: () => { this.recalculating = false; }
    });
  }

  deleteAgios(agios: AgiosResponseDto): void {
    this.confirmationService.confirm({
      message: `Êtes-vous sûr de vouloir supprimer l'agios "${agios.libelle}" ?`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.agiosService.deleteAgios(agios.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Agios supprimé.' });
            this.loadAgios(this.table.createLazyLoadMetadata());
          },
          error: () => { this.loadAgios(this.table.createLazyLoadMetadata()); }
        });
      }
    });
  }

  /** Menu du bouton « Exporter ». */
  readonly exportItems: MenuItem[] = [
    { label: 'PDF', icon: 'pi pi-file-pdf', command: () => this.exporter('pdf') },
    { label: 'Excel', icon: 'pi pi-file-excel', command: () => this.exporter('excel') },
  ];

  /** Un filtre est posé : le bouton de réinitialisation n'apparaît que dans ce cas. */
  get hasActiveFilter(): boolean {
    const f = this.filterForm.value;
    return !!(f.banque || f.status || f.libelle) || this.activeDateFilterCount > 0;
  }

  /** Une action qui n'est pas utilisable n'est pas affichée (la raison est donnée par le badge « Auto » ou par le statut). */
  peutModifier(agios: AgiosResponseDto): boolean {
    return !agios.individuel && agios.status !== Status.PAYE;
  }

  peutBasculer(agios: AgiosResponseDto): boolean {
    return !agios.individuel || agios.status === Status.PAYE;
  }

  peutSupprimer(agios: AgiosResponseDto): boolean {
    return !agios.individuel && agios.status !== Status.PAYE;
  }

  toggleAgiosStatus(agios: AgiosResponseDto): void {
    const message = agios.status === Status.PAYE
      ? 'Voulez-vous marquer cet agios comme prévu  ?' + ' ' + AVERTISSEMENT_RETOUR_EN_COURS
      : 'Voulez-vous marquer cet agios comme payé ?';

    this.confirmationService.confirm({
      message,
      header: 'Confirmation',
      icon: 'pi pi-info-circle',
      accept: () => {
        this.agiosService.toggleStatus(agios.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Statut modifié.' });
            this.loadAgios(this.table.createLazyLoadMetadata());
          },
          error: () => { this.loadAgios(this.table.createLazyLoadMetadata()); }
        });
      },
      reject: () => { this.loadAgios(this.table.createLazyLoadMetadata()); }
    });
  }

  getStatusSeverity(status: Status): 'success' | 'danger' | 'warning' | 'info' {
    return status === Status.PAYE ? 'success' : 'danger';
  }

  /**
   * Détail à consulter : le détail journalier des agios calculés jour par jour (facilité de caisse, droit constaté,
   * préfinancement trimestriel, factoring mensuel) ou la fiche de calcul d'une LCN ou d'un remboursement ; pas pour un complément.
   */
  aDetailJournalier(agios: AgiosResponseDto): boolean {
    return !agios.agiosPrincipalId
      && agios.periodicite != null
      && ['TRIMESTRIEL', 'MENSUEL', 'PAR_LCN', 'PAR_REMBOURSEMENT'].includes(agios.periodicite);
  }

  /** Un complément s'ajoute à un agios calculé déjà facturé qui n'est pas lui-même un complément. */
  peutAjouterComplement(agios: AgiosResponseDto): boolean {
    return agios.status === Status.PAYE && !agios.agiosPrincipalId && !!agios.typeAgios && agios.montantCalcule != null;
  }

  /** Ouvre la saisie d'un complément, avec l'agios principal déjà choisi. */
  ajouterComplement(agios?: AgiosResponseDto): void {
    this.router.navigate(['/portail/agios/new'], agios ? { queryParams: { principalId: agios.id } } : {});
  }

  /** Vrai si l'agios porte des compléments (la somme de leurs facturés est renseignée). */
  aDesComplements(agios: AgiosResponseDto): boolean {
    return agios.montantComplements != null;
  }

  complementsDe(principalId: number): AgiosResponseDto[] {
    return this.complementsOuverts.get(principalId) ?? [];
  }

  /** Déplie ou replie les compléments d'un agios principal sous sa ligne. */
  basculerComplements(agios: AgiosResponseDto): void {
    if (this.complementsOuverts.has(agios.id)) {
      this.complementsOuverts.delete(agios.id);
      return;
    }
    this.agiosService.getComplements(agios.id).subscribe(complements => this.complementsOuverts.set(agios.id, complements));
  }

  /** Après un rechargement de la liste : on oublie les principaux qui n'y sont plus et on relit les autres. */
  private actualiserComplementsOuverts(): void {
    const presents = new Set(this.agios.map(a => a.id));
    [...this.complementsOuverts.keys()].forEach(id => {
      if (!presents.has(id)) {
        this.complementsOuverts.delete(id);
        return;
      }
      this.agiosService.getComplements(id).subscribe(complements => this.complementsOuverts.set(id, complements));
    });
  }

  isSystemAdmin(): boolean {
    return this.authService.isSystemAdmin();
  }

  protected readonly Status = Status;
}
