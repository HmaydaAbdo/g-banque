import { Component, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule, DatePipe, DecimalPipe } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { MessageService, ConfirmationService, MenuItem, ScrollerOptions } from 'primeng/api';
import { DropdownModule } from "primeng/dropdown";
import { BreadcrumbModule } from "primeng/breadcrumb";
import { ConfirmDialogModule } from "primeng/confirmdialog";
import { ToastModule } from "primeng/toast";
import { TagModule } from "primeng/tag";
import { ButtonModule } from "primeng/button";
import { RippleModule } from "primeng/ripple";
import { TooltipModule } from "primeng/tooltip";
import { CalendarModule } from "primeng/calendar";

// Services & Enums
import { PrefinancementService } from '../../service/PrefinancementService';
import { MarcheService } from '../../../Marches/service/marche-service.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { AuthService } from "../../../../auth/services/auth.service";
import { Type } from '../../enums/Type';
import { Status } from '../../enums/Status';

// DTOs
import { PrefinancementResponseDTO } from '../../dtos/PrefinancementResponseDTO';
import { PrefinancementSearchDTO } from '../../dtos/PrefinancementSearchDTO';

import { DepassementComponent } from '../../../global/shared-components/depassement/depassement.component';
import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { filtreActif } from '../../../global/utils/filtre-actif';
import { PREFINANCEMENT_COLONNES_EXPORT } from '../../dtos/prefinancement-colonnes-export';

@Component({
  selector: 'app-prefinancements-list',
  standalone: true,
  templateUrl: './prefinancements-list.component.html',
  styleUrls: ['./prefinancements-list.component.scss'],
  imports: [
    ExportListeComponent,
    DepassementComponent,
    CommonModule,
    TableModule,
    DropdownModule,
    BreadcrumbModule,
    ConfirmDialogModule,
    ToastModule,
    ReactiveFormsModule,
    TagModule,
    ButtonModule,
    RippleModule,
    TooltipModule,
    RouterLink,
    DatePipe,
    DecimalPipe,
    CalendarModule
  ],
  providers: [MessageService, ConfirmationService]
})
export class PrefinancementsListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  searchForm!: FormGroup;
  prefinancements: PrefinancementResponseDTO[] = [];
  totalRecords = 0;
  loading = true;

  // Dropdown Marchés (Lazy + Virtual Scroll + Server Search)
  marchesOptions: any[] = [];
  marchesLoading = false;
  currentMarcheFilter = '';
  rowsPerPageMarches = 10;
  private marcheFilterTimeout: any;

  marchesScrollerOptions: ScrollerOptions = {
    delay: 250,
    showLoader: true,
    lazy: true,
    onLazyLoad: this.onLazyLoadMarches.bind(this)
  };

  // Autres données dropdowns
  banques: any[] = [];
  typeOptions: any[] = [];
  statusOptions: any[] = [];
  items: MenuItem[] = [];
  /** Téléchargement de l'export global en cours. */
  exportGlobalEnCours = false;

  /** Affiche/masque le panneau de recherche par période (fermé par défaut pour ne pas surcharger la barre de filtres). */
  showDatePanel = false;

  private readonly fb = inject(FormBuilder);
  private readonly prefinancementService = inject(PrefinancementService);
  private readonly banqueService = inject(BanqueService);
  private readonly marcheService = inject(MarcheService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);
  readonly authService = inject(AuthService);

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', routerLink: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', label: 'Préfinancements' },
    ];

    this.initForm();
    this.loadTypes();
    this.loadStatuses();
    this.loadBanquesSimple();
    this.initializeMarches();

    // Surveillance des changements de filtres avec debounce
    this.searchForm.valueChanges.subscribe(() => {
      if (this.table) {
        this.table.reset();
      }
    });
  }

  initForm(): void {
    this.searchForm = this.fb.group({
      marcheId: [null],
      banqueId: [null],
      type: [null],
      status: [null],
      dateEmissionFrom: [null],
      dateEmissionTo: [null],
      dateOperationFrom: [null],
      dateOperationTo: [null],
      dateValeurFrom: [null],
      dateValeurTo: [null]
    });
  }

  toggleDatePanel(): void {
    this.showDatePanel = !this.showDatePanel;
  }

  get activeDateFilterCount(): number {
    const v = this.searchForm.value;
    let count = 0;
    if (v.dateEmissionFrom || v.dateEmissionTo) count++;
    if (v.dateOperationFrom || v.dateOperationTo) count++;
    if (v.dateValeurFrom || v.dateValeurTo) count++;
    return count;
  }

  // --- LOGIQUE DROPDOWN MARCHÉS ---

  initializeMarches(filter: string = ''): void {
    this.marchesLoading = true;
    this.marcheService.getAllMarches({ numero: filter }, 0, this.rowsPerPageMarches, 'numero,asc').subscribe({
      next: (res) => {
        const total = res.page.totalElements;
        const data = res.content.map(m => ({ label: m.numero, value: m.id }));
        this.marchesOptions = Array.from({ length: total }).map(() => ({}));
        this.marchesOptions.splice(0, data.length, ...data);
        this.marchesOptions = [...this.marchesOptions];
        this.marchesLoading = false;
      },
      error: () => this.marchesLoading = false
    });
  }

  onLazyLoadMarches(event: any): void {
    const { first } = event;
    if (this.marchesOptions[first] && this.marchesOptions[first].value !== undefined) return;

    this.marchesLoading = true;
    const page = Math.floor(first / this.rowsPerPageMarches);

    this.marcheService.getAllMarches({ numero: this.currentMarcheFilter }, page, this.rowsPerPageMarches, 'numero,asc').subscribe({
      next: (res) => {
        const newItems = res.content.map(m => ({ label: m.numero, value: m.id }));
        this.marchesOptions.splice(first, newItems.length, ...newItems);
        this.marchesOptions = [...this.marchesOptions];
        this.marchesLoading = false;
      },
      error: () => this.marchesLoading = false
    });
  }

  onFilterMarches(event: any): void {
    const query = event.filter?.trim() || '';
    this.currentMarcheFilter = query;

    if (this.marcheFilterTimeout) clearTimeout(this.marcheFilterTimeout);
    this.marcheFilterTimeout = setTimeout(() => {
      this.initializeMarches(query);
    }, 400);
  }

  // --- LOGIQUE TABLE PRINCIPALE ---

  loadPrefinancements(event: TableLazyLoadEvent) {
    this.loading = true;
    const page = event.first ? event.first / (event.rows ?? 10) : 0;
    const size = event.rows ?? 10;
    const sortField = event.sortField ?? 'id';
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';
    const sort = `${sortField},${sortOrder}`;

    const searchCriteria: PrefinancementSearchDTO = {
      ...this.searchForm.value
    };

    this.prefinancementService.getAllPrefinancements(searchCriteria, page, size, sort)
      .subscribe({
        next: (res) => {
          this.prefinancements = res.content;
          this.totalRecords = res.page.totalElements;
          this.loading = false;
        },
        error: () => {
          this.loading = false;
        }
      });
  }

  loadBanquesSimple(): void {
    this.banqueService.getAllBanques({}, 0, 1000, 'nom,asc').subscribe(res => {
      this.banques = res.content.map(b => ({ label: b.nom, value: b.id }));
    });
  }

  loadTypes() {
    this.typeOptions = [
      { label: 'REMBOURSEMENT', value: Type.REMBOURSEMENT },
      { label: 'DEBLOCAGE', value: Type.DEBLOCAGE }
    ];
  }

  loadStatuses() {
    this.statusOptions = [
      { label: 'Prévu', value: Status.PREVU },
      { label: 'Payé', value: Status.PAYE }
    ];
  }

  clearFilters() {
    this.currentMarcheFilter = '';
    this.searchForm.reset({
      marcheId: null, banqueId: null, type: null, status: null,
      dateEmissionFrom: null, dateEmissionTo: null,
      dateOperationFrom: null, dateOperationTo: null,
      dateValeurFrom: null, dateValeurTo: null
    });
    this.initializeMarches();
  }

  deletePrefinancement(pref: PrefinancementResponseDTO) {
    this.confirmationService.confirm({
      message: `Supprimer le préfinancement de ${pref.montant} MAD ?`,
      header: 'Suppression',
      icon: 'pi pi-trash',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => {
        this.prefinancementService.deletePrefinancement(pref.id).subscribe({
          next: () => {
            this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Supprimé avec succès.' });
            this.table.reset();
          }
        });
      }
    });
  }

  /** Le bouton « Réinitialiser » n'apparaît que lorsqu'un filtre est posé. */
  get hasActiveFilter(): boolean {
    return filtreActif(this.searchForm.value);
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = PREFINANCEMENT_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'prefinancements';
  readonly infoBulleExport = "Exporte en PDF ou en Excel toutes les lignes correspondant aux filtres actifs, avec les colonnes de votre choix.";

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.prefinancementService.exporter({ ...this.searchForm.value }, format, colonnes);

  /** État global par marché (PDF) de tous les préfinancements, sans tenir compte des filtres. */
  exporterGlobal(): void {
    this.exportGlobalEnCours = true;
    this.prefinancementService.exportGlobalPdf().subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `prefinancements_global_${new Date().toISOString().slice(0, 10)}.pdf`;
        a.click();
        URL.revokeObjectURL(url);
        this.exportGlobalEnCours = false;
      },
      // L'erreur est affichée par l'intercepteur global : on arrête seulement le chargement.
      error: () => this.exportGlobalEnCours = false,
    });
  }

  protected readonly Status = Status;
}
