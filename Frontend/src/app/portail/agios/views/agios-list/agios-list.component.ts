import { Component, inject, OnInit, ViewChild } from '@angular/core';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { DatePipe, DecimalPipe, NgClass, NgTemplateOutlet } from '@angular/common';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ExportListeComponent, ExporterListe } from '../../../global/shared-components/export-liste/export-liste.component';
import { AGIOS_COLONNES_EXPORT } from '../../dtos/agios-colonnes-export';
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
import { SelectMarcheComponent } from '../../../Marches/components/select-marche/select-marche.component';
import { MarcheResponseDTO } from '../../../Marches/dtos/marche-response.dto';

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
    ExportListeComponent,
    SelectMarcheComponent,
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

    /* Filtre marché : même largeur que la liste des banques, sans pousser la barre hors de l'écran en largeur étroite. */
    .agios-filtre-marche { width: 16rem; max-width: 100%; }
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
  recalculating = false;

  filterForm = this.fb.group({
    banque:  [null as BanqueResponse | null],
    status:  [null as Status | null],
    libelle: [null as string | null],
    marcheId: [null as number | null],
    dateEmissionDebut: [null as Date | null],
    dateEmissionFin: [null as Date | null],
    dateOperationDebut: [null as Date | null],
    dateOperationFin: [null as Date | null],
    dateValeurDebut: [null as Date | null],
    dateValeurFin: [null as Date | null],
  });

  /** Compléments dépliés sous leur agios principal, par id du principal. */
  complementsOuverts = new Map<number, AgiosResponseDto[]>();
  /** Agios de marché dépliés sous leur fusion (GBAN-93), par id de la fusion. */
  membresOuverts = new Map<number, AgiosResponseDto[]>();
  /** Agios de marché choisis pour une fusion (GBAN-93), par id. */
  selectionFusion = new Map<number, AgiosResponseDto>();
  fusionEnCours = false;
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

    const { banque, status, libelle, marcheId, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    const searchCriteria: AgiosSearchDto = {
      banqueId: banque?.id,
      status:   status ?? undefined,
      libelle:  libelle ?? undefined,
      marcheId: marcheId ?? undefined,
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
          this.actualiserMembresOuverts();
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

  /** Filtre sur un marché actif : ses agios, et la fusion qui en contient un. */
  choisirMarche(marche: MarcheResponseDTO | null): void {
    this.filterForm.controls.marcheId.setValue(marche?.id ?? null);
    this.applyFilters();
  }

  clearFilters(): void {
    this.filterForm.reset();
    this.applyFilters();
  }

  // ── Fusion d'agios de marché (GBAN-93) ─────────────────────────────────────

  /** Agios de marché à payer, ni fusionné ni complément : il peut entrer dans une fusion. */
  peutFusionner(agios: AgiosResponseDto): boolean {
    return agios.status === Status.PREVU && agios.marcheId != null && !agios.agiosGroupeId && !agios.agiosPrincipalId;
  }

  /** Une fois un agios choisi, seuls ceux de la même banque, du même type et de la même période restent sélectionnables. */
  selectionnable(agios: AgiosResponseDto): boolean {
    if (!this.peutFusionner(agios)) return false;
    const reference = this.selectionFusion.values().next().value as AgiosResponseDto | undefined;
    return !reference || (reference.banqueId === agios.banqueId && reference.typeAgios === agios.typeAgios
      && reference.periodeNumero === agios.periodeNumero && reference.annee === agios.annee);
  }

  basculerSelection(agios: AgiosResponseDto): void {
    if (this.selectionFusion.has(agios.id)) {
      this.selectionFusion.delete(agios.id);
    } else if (this.selectionnable(agios)) {
      this.selectionFusion.set(agios.id, agios);
    }
  }

  viderSelection(): void {
    this.selectionFusion.clear();
  }

  /** Fusionne les agios choisis : une fusion à payer, rapprochée ensuite en une seule transaction. */
  fusionner(): void {
    if (this.selectionFusion.size < 2) return;
    this.fusionEnCours = true;
    this.agiosService.fusionner([...this.selectionFusion.keys()]).subscribe({
      next: groupe => {
        this.fusionEnCours = false;
        this.selectionFusion.clear();
        this.messageService.add({ severity: 'success', summary: 'Agios fusionnés', detail: groupe.libelle });
        this.loadAgios(this.table.createLazyLoadMetadata());
      },
      error: () => { this.fusionEnCours = false; }
    });
  }

  /** Une fusion à payer sans complément se défait. */
  peutDefusionner(agios: AgiosResponseDto): boolean {
    return agios.groupe && agios.status === Status.PREVU && agios.montantComplements == null;
  }

  defusionner(groupe: AgiosResponseDto): void {
    this.confirmationService.confirm({
      message: `Défaire la fusion « ${groupe.libelle} » ? Ses agios de marché redeviennent indépendants et se rapprochent chacun séparément.`,
      header: 'Défusionner',
      icon: 'pi pi-exclamation-triangle',
      accept: () => {
        this.agiosService.defusionner(groupe.id).subscribe({
          next: () => {
            this.membresOuverts.delete(groupe.id);
            this.messageService.add({ severity: 'success', summary: 'Fusion défaite', detail: groupe.libelle });
            this.loadAgios(this.table.createLazyLoadMetadata());
          },
          error: () => this.loadAgios(this.table.createLazyLoadMetadata())
        });
      }
    });
  }

  membresDe(groupeId: number): AgiosResponseDto[] {
    return this.membresOuverts.get(groupeId) ?? [];
  }

  /** Déplie ou replie les agios de marché d'une fusion sous sa ligne. */
  basculerMembres(groupe: AgiosResponseDto): void {
    if (this.membresOuverts.has(groupe.id)) {
      this.membresOuverts.delete(groupe.id);
      return;
    }
    this.agiosService.getMembres(groupe.id).subscribe(membres => this.membresOuverts.set(groupe.id, membres));
  }

  private actualiserMembresOuverts(): void {
    const presents = new Set(this.agios.map(a => a.id));
    [...this.membresOuverts.keys()].forEach(id => {
      if (!presents.has(id)) {
        this.membresOuverts.delete(id);
        return;
      }
      this.agiosService.getMembres(id).subscribe(membres => this.membresOuverts.set(id, membres));
    });
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = AGIOS_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'agios';

  /** Export PDF ou Excel de tous les agios correspondant aux filtres actifs, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) => {
    const { banque, status, libelle, marcheId, dateEmissionDebut, dateEmissionFin, dateOperationDebut, dateOperationFin, dateValeurDebut, dateValeurFin } = this.filterForm.getRawValue();
    const searchCriteria: AgiosSearchDto = {
      banqueId: banque?.id,
      status:   status ?? undefined,
      libelle:  libelle ?? undefined,
      marcheId: marcheId ?? undefined,
      dateEmissionDebut: dateEmissionDebut ?? undefined,
      dateEmissionFin: dateEmissionFin ?? undefined,
      dateOperationDebut: dateOperationDebut ?? undefined,
      dateOperationFin: dateOperationFin ?? undefined,
      dateValeurDebut: dateValeurDebut ?? undefined,
      dateValeurFin: dateValeurFin ?? undefined,
    };
    return this.agiosService.exporter(searchCriteria, format, colonnes);
  };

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

  /** Un filtre est posé : le bouton de réinitialisation n'apparaît que dans ce cas. */
  get hasActiveFilter(): boolean {
    const f = this.filterForm.value;
    return !!(f.banque || f.status || f.libelle || f.marcheId != null) || this.activeDateFilterCount > 0;
  }

  /** Une action qui n'est pas utilisable n'est pas affichée (la raison est donnée par le badge « Auto » ou par le statut). */
  peutModifier(agios: AgiosResponseDto): boolean {
    return !agios.individuel && agios.status !== Status.PAYE && !agios.agiosGroupeId;
  }

  /** Une fusion se défait (Défusionner) et un agios fusionné se libère d'abord : ni l'une ni l'autre ne se suppriment. */
  peutSupprimer(agios: AgiosResponseDto): boolean {
    return !agios.individuel && agios.status !== Status.PAYE && !agios.groupe && !agios.agiosGroupeId;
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
    return agios.status === Status.PAYE && !agios.agiosPrincipalId && !agios.agiosGroupeId && !!agios.typeAgios && agios.montantCalcule != null;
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
