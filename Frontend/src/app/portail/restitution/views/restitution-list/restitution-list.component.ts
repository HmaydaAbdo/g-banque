import { Component, OnInit, ViewChild } from '@angular/core';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { MessageService, ConfirmationService, MenuItem } from 'primeng/api';
import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';

// PrimeNG
import { DropdownModule } from 'primeng/dropdown';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';
import { TooltipModule } from 'primeng/tooltip';
import { InputTextModule } from 'primeng/inputtext';
import { TagModule } from 'primeng/tag';
import { ToolbarModule } from 'primeng/toolbar';
import { CalendarModule } from 'primeng/calendar';

// App imports
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { Status } from '../../../prefinancements/enums/Status';
import { PageResponse } from '../../../global/types/PageResponse';
import { RestitutionResponseDto } from '../../dtos/RestitutionResponseDto';
import { RestitutionSearchDto } from '../../dtos/RestitutionSearchDto';
import { RestitutionService } from '../../service/restitution.service';
import { AuthService } from "../../../../auth/services/auth.service";
import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { RESTITUTION_COLONNES_EXPORT } from '../../dtos/restitution-colonnes-export';

@Component({
  selector: 'app-restitution-list',
  standalone: true,
  imports: [
    ExportListeComponent,
    CommonModule, ReactiveFormsModule, TableModule, DropdownModule, ButtonModule, RippleModule,
    BreadcrumbModule, ConfirmDialogModule, ToastModule, TooltipModule, RouterModule,
    DatePipe, DecimalPipe, InputTextModule, TagModule, ToolbarModule, CalendarModule
  ],
  templateUrl: './restitution-list.component.html',
  providers: [MessageService, ConfirmationService]
})
export class RestitutionListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  restitutions: RestitutionResponseDto[] = [];
  totalRecords = 0;
  loading = true;

  searchCriteria: RestitutionSearchDto = {};

  filterForm = this.fb.group({
    banque: [null as BanqueResponse | null],
    status: [null as Status | null],
    libelle: [null as string | null],
    dateEmissionDebut: [null as Date | null],
    dateEmissionFin: [null as Date | null],
    dateOperationDebut: [null as Date | null],
    dateOperationFin: [null as Date | null],
    dateValeurDebut: [null as Date | null],
    dateValeurFin: [null as Date | null],
  });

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
  banquesLoading = false;
  statusOptions: { label: string; value: Status | null }[] = [];

  items: MenuItem[] = [];

  constructor(
    private restitutionService: RestitutionService,
    private banqueService: BanqueService,
    private messageService: MessageService,
    private confirmationService: ConfirmationService,
    private authService: AuthService,
    private fb: FormBuilder
  ) {}

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', route: '/portail/restitutions', label: 'Restitutions' },
    ];
    this.loadStatusOptions();
  }

  loadRestitutions(event: TableLazyLoadEvent) {
    this.loading = true;
    const page = event.first ? event.first / (event.rows ?? 10) : 0;
    const size = event.rows ?? 10;
    const sortField = event.sortField ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';
    const sort = `${sortField},${sortOrder}`;

    const { banque, status, libelle, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    this.searchCriteria.banqueId = banque?.id;
    this.searchCriteria.status = status ?? undefined;
    this.searchCriteria.libelle = libelle || undefined;
    this.searchCriteria.dateEmissionDebut = dateEmissionDebut ?? undefined;
    this.searchCriteria.dateEmissionFin = dateEmissionFin ?? undefined;
    this.searchCriteria.dateOperationDebut = dateOperationDebut ?? undefined;
    this.searchCriteria.dateOperationFin = dateOperationFin ?? undefined;
    this.searchCriteria.dateValeurDebut = dateValeurDebut ?? undefined;
    this.searchCriteria.dateValeurFin = dateValeurFin ?? undefined;

    this.restitutionService.searchRestitutions(this.searchCriteria, page, size, sort)
      .subscribe({
        next: (res: PageResponse<RestitutionResponseDto>) => {
          this.restitutions = res.content;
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
    this.banqueService.getAllBanques({}, Math.floor(event.first / event.rows), event.rows, 'nom,asc')
      .subscribe({
        next: res => {
          this.banques = res.content;
          this.banquesLoading = false;
        },
        error: () => this.banquesLoading = false
      });
  }

  loadStatusOptions() {
    this.statusOptions = Object.values(Status).map(s => ({ label: s, value: s }));
  }

  applyFilters() {
    if (this.table) setTimeout(() => this.table.reset(), 0);
  }

  clearFilters(): void {
    this.filterForm.reset();
    this.applyFilters();
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = RESTITUTION_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'restitutions';

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) => {
    const { banque, status, libelle, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    this.searchCriteria.banqueId = banque?.id;
    this.searchCriteria.status = status ?? undefined;
    this.searchCriteria.libelle = libelle || undefined;
    this.searchCriteria.dateEmissionDebut = dateEmissionDebut ?? undefined;
    this.searchCriteria.dateEmissionFin = dateEmissionFin ?? undefined;
    this.searchCriteria.dateOperationDebut = dateOperationDebut ?? undefined;
    this.searchCriteria.dateOperationFin = dateOperationFin ?? undefined;
    this.searchCriteria.dateValeurDebut = dateValeurDebut ?? undefined;
    this.searchCriteria.dateValeurFin = dateValeurFin ?? undefined;
    return this.restitutionService.exporter(this.searchCriteria, format, colonnes);
  };

  deleteRestitution(restitution: RestitutionResponseDto) {
    this.confirmationService.confirm({
      message: `Supprimer la restitution "${restitution.libelle}" ?`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.restitutionService.deleteRestitution(restitution.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Supprimé.' });
            this.loadRestitutions(this.table.createLazyLoadMetadata());
          },
          error: (err) => console.error('Erreur lors de la suppression de la restitution:', err)
        });
      }
    });
  }

  getStatusSeverity(status: Status): 'success' | 'danger' | 'warning' | 'info' {
    return status === Status.PAYE ? 'success' : 'danger';
  }

  isAdmin(): boolean {
    return this.authService.isAdmin();
  }

  protected readonly Status = Status;
}
