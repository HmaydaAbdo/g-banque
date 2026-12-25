import { DecimalPipe, NgClass } from '@angular/common';
import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { MenuItem, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { RippleModule } from 'primeng/ripple';
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { Subscription } from 'rxjs';

import { ExporterListe, ExportListeComponent } from '../../../../global/shared-components/export-liste/export-liste.component';
import { ENDETTEMENT_LEASING_COLONNES_EXPORT } from '../../dtos/endettement-leasing-colonnes-export';
import { EndettementLeasing, LigneEndettement, PeriodeEndettement } from '../../dtos/endettement-leasing';
import { EndettementLeasingService } from '../../services/endettement-leasing.service';

/** Évolution mensuelle de l'endettement leasing sur une année ou une plage d'années (GBAN-101). */
@Component({
  selector: 'app-endettement-leasing',
  standalone: true,
  imports: [
    ExportListeComponent, ReactiveFormsModule, TableModule, ButtonModule, RippleModule, BreadcrumbModule, CalendarModule,
    TooltipModule, RouterLink, RouterLinkActive, PrimeTemplate, DecimalPipe, NgClass,
  ],
  templateUrl: './endettement-leasing.component.html',
  styles: [`
    /* Ligne de total alignée sur les colonnes de la liste (classe commune liste-erp, qui ne couvre pas les pieds de tableau). */
    :host ::ng-deep .liste-erp .p-datatable-tfoot > tr > td {
      border-width: 1px 0; border-color: var(--color-border); padding: 0.25rem 0.75rem; height: 3rem;
      background: var(--color-surface-2); color: var(--color-text-primary); font-variant-numeric: tabular-nums;
    }
  `],
})
export class EndettementLeasingComponent implements OnInit {
  private readonly service = inject(EndettementLeasingService);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  private readonly anneeCourante = new Date().getFullYear();
  /** Bornes acceptées par le backend. */
  readonly anneeMinimale = new Date(2000, 0, 1);
  readonly anneeMaximale = new Date(2100, 0, 1);

  /** L'année en cours est affichée par défaut. */
  readonly filterForm = this.fb.nonNullable.group({
    debut: [new Date(this.anneeCourante, 0, 1)],
    fin: [new Date(this.anneeCourante, 0, 1)],
  });

  tableau: EndettementLeasing | null = null;
  /** Lignes du corps du tableau : le cumul puis les mois ; vide si la période ne compte aucun montant. */
  lignes: LigneEndettement[] = [];
  loading = true;
  erreur = false;
  private chargement?: Subscription;

  readonly colonnesExport = ENDETTEMENT_LEASING_COLONNES_EXPORT;
  readonly nomFichierExport = 'endettement_leasing';

  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-chart-line', route: '/portail/leasing/endettement', label: 'Endettement leasing' },
  ];

  /** Export PDF ou Excel du tableau de la période affichée, avec les colonnes choisies. */
  readonly exporter: ExporterListe = (format, colonnes) => this.service.exporter(format, this.periode(), colonnes);

  ngOnInit(): void {
    this.charger();
  }

  /** Une année de début postérieure à la fin ramène la fin sur la même année. */
  changerDebut(): void {
    const { debut, fin } = this.filterForm.getRawValue();
    if (debut > fin) this.filterForm.patchValue({ fin: debut });
    this.charger();
  }

  /** Une année de fin antérieure au début ramène le début sur la même année. */
  changerFin(): void {
    const { debut, fin } = this.filterForm.getRawValue();
    if (fin < debut) this.filterForm.patchValue({ debut: fin });
    this.charger();
  }

  get hasActiveFilter(): boolean {
    const { anneeDebut, anneeFin } = this.periode();
    return anneeDebut !== this.anneeCourante || anneeFin !== this.anneeCourante;
  }

  clearFilters(): void {
    this.filterForm.reset();
    this.charger();
  }

  charger(): void {
    // Un changement de période rapide annule la demande précédente : seule la dernière s'affiche.
    this.chargement?.unsubscribe();
    this.loading = true;
    this.erreur = false;
    this.tableau = null;
    this.lignes = [];
    this.chargement = this.service.calculer(this.periode()).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: tableau => {
        this.tableau = tableau;
        const lignes = [tableau.cumul, ...tableau.mois];
        this.lignes = lignes.some(l => l.prelevement !== 0 || l.investissement !== 0) ? lignes : [];
        this.loading = false;
      },
      // Le message d'erreur est affiché par l'intercepteur global.
      error: () => {
        this.erreur = true;
        this.loading = false;
      },
    });
  }

  private periode(): PeriodeEndettement {
    const { debut, fin } = this.filterForm.getRawValue();
    return { anneeDebut: debut.getFullYear(), anneeFin: fin.getFullYear() };
  }
}
