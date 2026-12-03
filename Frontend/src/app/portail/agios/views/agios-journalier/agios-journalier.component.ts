import { Component, inject, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { TagModule } from 'primeng/tag';
import { DropdownModule } from 'primeng/dropdown';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MenuItem, PrimeTemplate } from 'primeng/api';

import { AgiosService } from '../../service/agios.service';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { AgiosFicheCalculResponseDto } from '../../dtos/AgiosFicheCalculResponseDto';
import { AgiosJournalierResponseDto } from '../../dtos/AgiosJournalierResponseDto';
import { TypeAgios, TypeAgiosLabels } from '../../enums/TypeAgios';

/** Détail journalier porté par un agios (GBAN-24) : un jour par ligne, lu depuis l'agios de la liste. */
@Component({
  selector: 'app-agios-journalier',
  standalone: true,
  imports: [
    TableModule,
    ButtonModule,
    RippleModule,
    BreadcrumbModule,
    TagModule,
    DropdownModule,
    ReactiveFormsModule,
    PrimeTemplate,
    RouterLink,
    DatePipe,
    DecimalPipe,
    NgClass,
  ],
  templateUrl: './agios-journalier.component.html',
})
export class AgiosJournalierComponent implements OnInit {

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly agiosService = inject(AgiosService);

  agios?: AgiosResponseDto;
  jours: AgiosJournalierResponseDto[] = [];
  /** Renseignée pour un agios sur LCN ou sur remboursement : leurs intérêts se calculent en une fois, sans détail jour par jour. */
  fiche?: AgiosFicheCalculResponseDto;
  loading = true;

  /** Filtre marché du détail journalier (préfinancement, droit constaté, factoring) : vide = tous les marchés. */
  readonly marcheControl = new FormControl<number | null>(null);
  /** Marchés présents dans le détail de l'agios, par numéro. */
  marcheOptions: { label: string; value: number }[] = [];

  readonly items: MenuItem[] = [
    { label: 'Agios', icon: 'pi pi-home', route: '/portail/agios' },
    { label: 'Détail journalier' },
  ];

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.agiosService.getById(id).subscribe({
      next: agios => {
        this.agios = agios;
        if (agios.periodicite === 'PAR_LCN' || agios.periodicite === 'PAR_REMBOURSEMENT') {
          this.chargerFiche(id);
        } else {
          this.chargerJours(id);
        }
      },
      error: () => (this.loading = false),
    });
  }

  private chargerJours(id: number): void {
    this.agiosService.getDetailJournalier(id).subscribe({
      next: jours => {
        this.jours = jours;
        this.marcheOptions = this.extraireMarches(jours);
        this.loading = false;
      },
      error: () => (this.loading = false),
    });
  }

  private chargerFiche(id: number): void {
    this.agiosService.getFicheCalcul(id).subscribe({
      next: fiche => {
        this.fiche = fiche;
        this.loading = false;
      },
      error: () => (this.loading = false),
    });
  }

  private extraireMarches(jours: AgiosJournalierResponseDto[]): { label: string; value: number }[] {
    const marches = new Map<number, string>();
    jours.forEach(j => {
      if (j.marcheId != null) marches.set(j.marcheId, j.marcheNumero || String(j.marcheId));
    });
    return [...marches]
      .map(([value, label]) => ({ label, value }))
      .sort((a, b) => a.label.localeCompare(b.label, 'fr', { numeric: true }));
  }

  reinitialiserMarche(): void {
    this.marcheControl.setValue(null);
  }

  retour(): void {
    this.router.navigate(['/portail/agios']);
  }

  get typeLabel(): string {
    return this.agios?.typeAgios ? (TypeAgiosLabels[this.agios.typeAgios as TypeAgios] ?? this.agios.typeAgios) : '';
  }

  get periodeLabel(): string {
    const a = this.agios;
    if (a?.periodicite === 'PAR_LCN') return a.annee ? String(a.annee) : '';
    if (!a?.annee || a.periodeNumero == null || (a.periodicite !== 'MENSUEL' && a.periodicite !== 'TRIMESTRIEL')) return '';
    return `${a.periodicite === 'MENSUEL' ? 'M' : 'T'}${a.periodeNumero} ${a.annee}`;
  }

  /** Vrai dès qu'un jour est rattaché à un marché (préfinancement, droit constaté, factoring) : la colonne Marché s'affiche. */
  get avecMarche(): boolean {
    return this.jours.some(j => !!j.marcheNumero);
  }

  /** Le filtre n'a de sens que si l'agios couvre au moins deux marchés. */
  get filtreMarcheVisible(): boolean {
    return this.marcheOptions.length > 1;
  }

  /** Jours du marché choisi, ou tous les jours sans filtre. Les totaux suivent ce qui est affiché. */
  get joursAffiches(): AgiosJournalierResponseDto[] {
    const marcheId = this.marcheControl.value;
    return marcheId == null ? this.jours : this.jours.filter(j => j.marcheId === marcheId);
  }

  get totalHT(): number {
    return this.joursAffiches.reduce((s, j) => s + j.agiosHT, 0);
  }

  get totalTVA(): number {
    return this.joursAffiches.reduce((s, j) => s + j.tva, 0);
  }

  get totalTTC(): number {
    return this.joursAffiches.reduce((s, j) => s + j.agiosTTC, 0);
  }
}
