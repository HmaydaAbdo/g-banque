import { Component, inject, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { TagModule } from 'primeng/tag';
import { MenuItem, PrimeTemplate } from 'primeng/api';

import { AgiosService } from '../../service/agios.service';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { AgiosFicheCalculResponseDto } from '../../dtos/AgiosFicheCalculResponseDto';
import { AgiosJournalierResponseDto } from '../../../agios-calcul/dtos/AgiosJournalierResponseDto';
import { TypeAgios, TypeAgiosLabels } from '../../../agios-calcul/enums/TypeAgios';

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

  get totalHT(): number {
    return this.jours.reduce((s, j) => s + j.agiosHT, 0);
  }

  get totalTVA(): number {
    return this.jours.reduce((s, j) => s + j.tva, 0);
  }

  get totalTTC(): number {
    return this.jours.reduce((s, j) => s + j.agiosTTC, 0);
  }
}
