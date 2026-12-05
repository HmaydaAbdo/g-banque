import { Component, OnInit, ViewChild } from '@angular/core';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { MessageService, ConfirmationService, MenuItem, PrimeTemplate } from 'primeng/api';
import { CommonModule, DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { DropdownModule } from 'primeng/dropdown';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';
import { RouterLink } from '@angular/router';
import { TagModule } from 'primeng/tag';
import { ToolbarModule } from 'primeng/toolbar';
import { InputTextModule } from 'primeng/inputtext';
import { CalendarModule } from 'primeng/calendar';

import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { Status } from "../../../prefinancements/enums/Status";
import { PageResponse } from "../../../global/types/PageResponse";
import { PrelevementResponseDto } from "../../dtos/PrelevementResponseDto";
import { PrelevementSearchDto } from "../../dtos/PrelevementSearchDto";
import { PrelevementService } from "../../service/prelevement.service";
import { AuthService } from "../../../../auth/services/auth.service";

import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { PRELEVEMENT_COLONNES_EXPORT } from '../../dtos/prelevement-colonnes-export';
import { filtreActif } from '../../../global/utils/filtre-actif';
import { toLocalDateString } from '../../../global/types/date.utils';

@Component({
  selector: 'app-prelevement-list',
  standalone: true,
  imports: [
    ExportListeComponent,
    CommonModule,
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
    InputTextModule,
    TagModule,
    ToolbarModule,
    CalendarModule
  ],
  templateUrl: './prelevement-list.component.html',
  styleUrl: './prelevement-list.component.scss',
  providers: [MessageService, ConfirmationService]
})
export class PrelevementListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  prelevements: PrelevementResponseDto[] = [];
  totalRecords = 0;
  loading = true;

  // Filtres
  searchCriteria: PrelevementSearchDto = {};

  filterForm = this.fb.group({
    banque: [null as BanqueResponse | null],
    status: [null as Status | null],
    libelle: [null as string | null],
    dateEmissionFrom: [null as Date | null],
    dateEmissionTo: [null as Date | null],
  });

  showDatePanel = false;

  banques: BanqueResponse[] = [];
  banquesTotal = 0;
  banquesLoading = false;
  statusOptions: { label: string; value: Status | null }[] = [];

  // Fil d'Ariane
  items: MenuItem[] = [];

  constructor(
    private prelevementService: PrelevementService,
    private banqueService: BanqueService,
    private messageService: MessageService,
    private confirmationService: ConfirmationService,
    private authService: AuthService,
    private fb: FormBuilder
  ) {}

  /** Le bouton « Réinitialiser » n'apparaît que lorsqu'un filtre est posé. */
  get hasActiveFilter(): boolean {
    return filtreActif(this.filterForm.getRawValue());
  }

  /** Nombre de périodes posées, affiché sur le bouton « Période ». */
  get activeDateFilterCount(): number {
    const { dateEmissionFrom, dateEmissionTo } = this.filterForm.getRawValue();
    return dateEmissionFrom || dateEmissionTo ? 1 : 0;
  }

  toggleDatePanel(): void {
    this.showDatePanel = !this.showDatePanel;
  }

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', route: '/portail/prelevements', label: 'Prélèvements' },
    ];
    this.loadStatusOptions();
  }

  loadPrelevements(event: TableLazyLoadEvent) {
    this.loading = true;
    const page = event.first ? event.first / (event.rows ?? 10) : 0;
    const size = event.rows ?? 10;
    const sortField = event.sortField ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';
    const sort = `${sortField},${sortOrder}`;

    this.searchCriteria = this.criteres();

    this.prelevementService.searchPrelevements(this.searchCriteria, page, size, sort)
      .subscribe({
        next: (res: PageResponse<PrelevementResponseDto>) => {
          this.prelevements = res.content;
          this.totalRecords = res.page.totalElements;
          this.loading = false;
        },
        error: () => {
          this.loading = false;
        }
      });
  }

  loadBanquesLazy(event: any) {
    this.banquesLoading = true;
    const page = Math.floor((event.first ?? 0) / (event.rows ?? 10));
    const size = event.rows ?? 10;
    this.banqueService.getAllBanques({}, page, size, 'nom,asc')
      .subscribe({
        next: res => {
          this.banques = res.content;
          this.banquesTotal = res.page.totalElements;
          this.banquesLoading = false;
        },
        error: () => this.banquesLoading = false
      });
  }

  loadStatusOptions() {
    this.statusOptions = Object.values(Status).map(s => ({
      label: s,
      value: s
    }));
  }

  applyFilters() {
    if (this.table) {
      setTimeout(() => this.table.reset(), 0);
    }
  }

  clearFilters(): void {
    this.filterForm.reset();
    this.applyFilters();
  }

  deletePrelevement(prelevement: PrelevementResponseDto) {
    this.confirmationService.confirm({
      message: `Êtes-vous sûr de vouloir supprimer le prélèvement "${prelevement.libelle}" ?`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.prelevementService.deletePrelevement(prelevement.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Succès',
              detail: 'Prélèvement supprimé.'
            });
            this.loadPrelevements(this.table.createLazyLoadMetadata());
          }
        });
      }
    });
  }

  /**
   * Retourne la couleur du tag en fonction du statut
   */
  getStatusSeverity(status: Status): 'success' | 'danger' | 'warning' | 'info' {
    return status === Status.PAYE ? 'success' : 'danger';
  }

  isAdmin(): boolean {
    return this.authService.isAdmin();
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = PRELEVEMENT_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'prelevements';

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.prelevementService.exporter(this.criteres(), format, colonnes);

  /** Critères lus dans la barre de filtres, communs à la liste et à l'export. */
  private criteres(): PrelevementSearchDto {
    const { banque, status, libelle, dateEmissionFrom, dateEmissionTo } = this.filterForm.getRawValue();
    return {
      banqueId: banque?.id,
      status: status ?? undefined,
      libelle: libelle ? libelle : undefined,
      dateEmissionFrom: toLocalDateString(dateEmissionFrom),
      dateEmissionTo: toLocalDateString(dateEmissionTo),
    };
  }

  protected readonly Status = Status;
}
