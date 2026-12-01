import { Component, OnInit, ViewChild, OnDestroy, inject } from '@angular/core';
import { CommonModule, DatePipe, CurrencyPipe, DecimalPipe } from '@angular/common';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { ToolbarModule } from 'primeng/toolbar';
import { InputTextModule } from 'primeng/inputtext';
import { ReactiveFormsModule, FormBuilder, FormGroup } from '@angular/forms';
import { Subscription, debounceTime, distinctUntilChanged } from 'rxjs';
import { MenuItem } from 'primeng/api';
import { DropdownModule } from 'primeng/dropdown';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { RouterLinkActive, RouterModule } from "@angular/router";
import { Ripple } from "primeng/ripple";
import { CalendarModule } from "primeng/calendar";

// DTOs & Services
import { TransactionResponseDto } from "../../dtos/TransactionResponseDto";
import { TransactionService } from "../../service/TransactionService";
import { BanqueService } from "../../../comptes-bancaire/services/BanqueService";
import { TransactionSource } from "../../dtos/TransactionSource";
import { TransactionSearchDto } from "../../dtos/TransactionSearchDto";
import {MultiSelectModule} from "primeng/multiselect";

import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { HISTORIQUE_COLONNES_EXPORT } from '../../dtos/historique-colonnes-export';
import { filtreActif } from '../../../global/utils/filtre-actif';
@Component({
  selector: 'app-transaction-history',
  standalone: true,
  imports: [
    ExportListeComponent,
    CommonModule, RouterModule, TableModule, ButtonModule,
    ToolbarModule, InputTextModule, ReactiveFormsModule,
    DropdownModule, TagModule, BreadcrumbModule, RouterLinkActive,
    TooltipModule, Ripple, MultiSelectModule, CalendarModule
  ],
  templateUrl: './transaction-history.component.html',
  styleUrl: './transaction-history.component.scss',
  providers: [DatePipe, CurrencyPipe, DecimalPipe]
})
export class TransactionHistoryComponent implements OnInit, OnDestroy {

  private readonly transactionService = inject(TransactionService);
  private readonly banqueService = inject(BanqueService);
  private readonly fb = inject(FormBuilder);

  @ViewChild('dt') dt!: Table;

  transactions: TransactionResponseDto[] = [];
  totalRecords: number = 0;
  loading: boolean = false;

  searchForm!: FormGroup;
  sourcesOptions: string[] = [];
  banquesOptions: { label: string, value: number | null }[] = [];
  statutOptions = [
    { label: 'Toutes les transactions', value: null },
    { label: 'Rapprochement en cours', value: 'EN_COURS' },
    { label: 'Clôture provisoire', value: 'CLOTURE_PROVISOIRE' },
    { label: 'Clôturé définitivement', value: 'CLOTURE_DEFINITIVE' }
  ];

  getStatutLabel(statut: string): string {
    switch (statut) {
      case 'EN_COURS':           return 'En cours';
      case 'CLOTURE_PROVISOIRE': return 'Clôture provisoire';
      case 'CLOTURE_DEFINITIVE': return 'Clôturé définitivement';
      default:                   return statut;
    }
  }

  getStatutSeverity(statut: string): 'success' | 'info' | 'warning' | 'danger' {
    switch (statut) {
      case 'EN_COURS':           return 'warning';
      case 'CLOTURE_PROVISOIRE': return 'info';
      case 'CLOTURE_DEFINITIVE': return 'success';
      default:                   return 'warning';
    }
  }

  items: MenuItem[] | undefined;
  private subscriptions: Subscription[] = [];

  /** Le bouton « Réinitialiser » n'apparaît que lorsqu'un filtre est posé. */
  get hasActiveFilter(): boolean {
    return filtreActif(this.searchForm.getRawValue());
  }

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: "Accueil" },
      { label: "Historique des transactions" },
    ];

    this.sourcesOptions = Object.values(TransactionSource);
    this.initSearchForm();
    this.loadBanques();
  }

  ngOnDestroy(): void {
    this.subscriptions.forEach(sub => sub.unsubscribe());
  }

  /** Affiche/masque le panneau de recherche par période (fermé par défaut). */
  showDatePanel = false;

  initSearchForm(): void {
    this.searchForm = this.fb.group({
      libelle: [''],
      banqueId: [null],
      transactionSources: [null],
      montant:[null],
      statutRapprochement: [null],
      dateEmissionDebut: [null],
      dateEmissionFin: [null],
      dateOperationDebut: [null],
      dateOperationFin: [null],
      dateValeurDebut: [null],
      dateValeurFin: [null]
    });

    const sub = this.searchForm.valueChanges
      .pipe(
        debounceTime(400),
        distinctUntilChanged((prev, curr) => JSON.stringify(prev) === JSON.stringify(curr))
      )
      .subscribe(() => this.onSearch());

    this.subscriptions.push(sub);
  }

  toggleDatePanel(): void {
    this.showDatePanel = !this.showDatePanel;
  }

  get activeDateFilterCount(): number {
    const v = this.searchForm.value;
    let count = 0;
    if (v.dateEmissionDebut || v.dateEmissionFin) count++;
    if (v.dateOperationDebut || v.dateOperationFin) count++;
    if (v.dateValeurDebut || v.dateValeurFin) count++;
    return count;
  }

  loadBanques(): void {
    this.banqueService.getAllBanques({}, 0, 1000, 'nom,asc').subscribe({
      next: (res) => {
        this.banquesOptions = [
          { label: 'Toutes les banques', value: null },
          ...res.content.map(b => ({ label: b.nom, value: b.id! }))
        ];
      }
    });
  }

  loadTransactions(event: TableLazyLoadEvent): void {
    this.loading = true;

    const searchDto: TransactionSearchDto = this.searchForm.value;
    const page = event.first! / event.rows!;
    const size = event.rows!;
    const sort = event.sortField ? `${event.sortField},${event.sortOrder === 1 ? 'asc' : 'desc'}` : 'dateEmission,desc';

    this.transactionService.getTransactionHistory(searchDto, page, size, sort).subscribe({
      next: (res) => {
        this.transactions = res.content;
        this.totalRecords = res.page.totalElements;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  onSearch(): void {
    if (this.dt) {
      this.dt.first = 0;
      this.loadTransactions(this.dt.createLazyLoadMetadata());
    }
  }

  clearSearch(): void {
    this.searchForm.reset();
    this.onSearch();
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = HISTORIQUE_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'historique_transactions';

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.transactionService.exportTransactionHistory(this.searchForm.value, format, colonnes);
}
