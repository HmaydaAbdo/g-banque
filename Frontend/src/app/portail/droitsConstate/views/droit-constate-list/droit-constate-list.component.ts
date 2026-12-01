import { Component, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule, DatePipe, DecimalPipe } from "@angular/common";
import { FormBuilder, FormGroup, ReactiveFormsModule } from "@angular/forms";
import { RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';

// PrimeNG
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { ConfirmationService, MenuItem, MessageService, ScrollerOptions } from 'primeng/api';
import { ButtonModule } from "primeng/button";
import { RippleModule } from "primeng/ripple";
import { DropdownModule } from "primeng/dropdown";
import { BreadcrumbModule } from "primeng/breadcrumb";
import { ConfirmDialogModule } from "primeng/confirmdialog";
import { ToastModule } from "primeng/toast";
import { TagModule } from "primeng/tag";
import { TooltipModule } from 'primeng/tooltip';
import { CalendarModule } from 'primeng/calendar';

// Services & DTOs
import { DroitConstateService } from "../../service/DroitConstateService";
import { MarcheService } from '../../../Marches/service/marche-service.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { AuthService } from "../../../../auth/services/auth.service";
import { Status } from "../../../prefinancements/enums/Status";
import { Type } from "../../../prefinancements/enums/Type";
import {DroitConstateResponseDto} from "../../dtos/DroitConstateResponseDto";

import { DepassementComponent } from '../../../global/shared-components/depassement/depassement.component';
import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { filtreActif } from '../../../global/utils/filtre-actif';
import { DROIT_CONSTATE_COLONNES_EXPORT } from '../../dtos/droit-constate-colonnes-export';

@Component({
  selector: 'app-droit-constate-list',
  standalone: true,
  templateUrl: './droit-constate-list.component.html',
  imports: [
    ExportListeComponent,
    DepassementComponent,
    CommonModule, ReactiveFormsModule, RouterLink,
    TableModule, ButtonModule, RippleModule, DropdownModule,
    BreadcrumbModule, ConfirmDialogModule, ToastModule,
    TagModule, TooltipModule, DatePipe, DecimalPipe, CalendarModule
  ],
  providers: [MessageService, ConfirmationService]
})
export class DroitConstateListComponent implements OnInit {
  @ViewChild('dt') table!: Table;

  searchForm!: FormGroup; // Utilisation de Reactive Forms
  droitsConstates: any[] = [];
  totalRecords = 0;
  loading = true;
  items: MenuItem[] = [];

  // Configuration Marchés
  marchesOptions: any[] = [];
  marchesLoading = false;
  currentMarcheFilter = '';
  rowsPerPageMarches = 10;
  private marcheFilterTimeout: any;

  // Configuration du scroller identique à votre exemple de référence
  marchesScrollerOptions: ScrollerOptions = {
    delay: 250,
    showLoader: true,
    lazy: true,
    onLazyLoad: this.onLazyLoadMarches.bind(this)
  };

  banquesOptions: any[] = [];
  /** Téléchargement de l'export global en cours. */
  exportGlobalEnCours = false;

  /** Affiche/masque le panneau de recherche par période (fermé par défaut pour ne pas surcharger la barre de filtres). */
  showDatePanel = false;

  private readonly fb = inject(FormBuilder);
  private readonly droitConstateService = inject(DroitConstateService);
  private readonly banqueService = inject(BanqueService);
  private readonly marcheService = inject(MarcheService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);
  public readonly authService = inject(AuthService);

  ngOnInit(): void {
    this.items = [
      { icon: 'pi pi-home', routerLink: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', label: 'Droits constatés' },
    ];

    this.initForm();
    this.initializeMarches(); // On charge les premiers marchés
    this.loadBanquesSimple(); // On charge les banques

    // Recharger la table automatiquement quand les filtres changent
    this.searchForm.valueChanges.pipe(
      debounceTime(400),
      distinctUntilChanged()
    ).subscribe(() => {
      if (this.table) this.table.reset();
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

  // --- LOGIQUE MARCHÉS (Inspirée de votre exemple de référence) ---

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
        const data = res.content.map(m => ({ label: m.numero, value: m.id }));
        this.marchesOptions.splice(first, data.length, ...data);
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
    this.marcheFilterTimeout = setTimeout(() => this.initializeMarches(query), 400);
  }

  loadBanquesSimple(): void {
    this.banqueService.getAllBanques({}, 0, 1000, 'nom,asc').subscribe(res => {
      this.banquesOptions = res.content.map(b => ({ label: b.nom, value: b.id }));
    });
  }

  // --- LOGIQUE TABLE ---

  loadDroitsConstates(event: TableLazyLoadEvent) {
    this.loading = true;
    const page = event.first ? event.first / (event.rows ?? 10) : 0;
    const size = event.rows ?? 10;
    const sort = `${event.sortField ?? 'id'},${event.sortOrder === 1 ? 'asc' : 'desc'}`;

    // On utilise les valeurs du formulaire réactif
    const criteria = this.searchForm.value;

    this.droitConstateService.getAllDroitConstates(criteria, page, size, sort).subscribe({
      next: (res) => {
        this.droitsConstates = res.content;
        this.totalRecords = res.page.totalElements;
        this.loading = false;
      },
      error: () => this.loading = false
    });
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

  /** Delete a droit constaté */
  deleteDroitConstate(dc: DroitConstateResponseDto) {
    this.confirmationService.confirm({
      message: `Supprimer le droit constaté d'un montant de ${dc.montant} MAD ?`,
      accept: () => {
        this.droitConstateService.deleteDroitConstate(dc.id).subscribe({
          next: () => {
            this.messageService.add({severity: 'success', summary: 'Succès', detail: 'Droit constaté supprimé.'});
            this.loadDroitsConstates(this.table.createLazyLoadMetadata());
          },
          error: () => {}
        });
      }
    });
  }
  /** Le bouton « Réinitialiser » n'apparaît que lorsqu'un filtre est posé. */
  get hasActiveFilter(): boolean {
    return filtreActif(this.searchForm.value);
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = DROIT_CONSTATE_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'droits_constates';
  readonly infoBulleExport = "Exporte en PDF ou en Excel toutes les lignes correspondant aux filtres actifs, avec les colonnes de votre choix.";

  /** Export PDF ou Excel de toutes les lignes correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.droitConstateService.exporter({ ...this.searchForm.value }, format, colonnes);

  /** État global par marché (PDF) de tous les droits constatés, sans tenir compte des filtres. */
  exporterGlobal(): void {
    this.exportGlobalEnCours = true;
    this.droitConstateService.exportGlobalPdf().subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `droits_constates_global_${new Date().toISOString().slice(0, 10)}.pdf`;
        a.click();
        URL.revokeObjectURL(url);
        this.exportGlobalEnCours = false;
      },
      // L'erreur est affichée par l'intercepteur global : on arrête seulement le chargement.
      error: () => this.exportGlobalEnCours = false,
    });
  }

  protected readonly Status = Status;
  protected readonly Type = Type;
}
