import { Component, EventEmitter, inject, Input, OnChanges, Output, SimpleChanges } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { DialogModule } from 'primeng/dialog';
import { ButtonModule } from 'primeng/button';

import { AgiosService } from '../../service/agios.service';
import { AgiosFusionCandidatDto } from '../../dtos/AgiosFusionCandidatDto';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { TypeAgios, TypeAgiosLabels } from '../../enums/TypeAgios';

/**
 * Fenêtre « Fusionner des agios » (décision HMAYDA du 04/12/2026) : elle ne propose que les groupes réellement
 * fusionnables (agios de marché à payer d'une même banque, d'un même type et d'une même période, au moins deux).
 * On choisit un groupe, on garde les marchés voulus (tous cochés au départ), puis on fusionne.
 */
@Component({
  selector: 'app-fusion-agios-dialog',
  standalone: true,
  imports: [DialogModule, ButtonModule, DecimalPipe],
  templateUrl: './fusion-agios-dialog.component.html',
  styleUrl: './fusion-agios-dialog.component.scss',
})
export class FusionAgiosDialogComponent implements OnChanges {
  @Input() visible = false;
  @Output() visibleChange = new EventEmitter<boolean>();
  /** Émis avec la fusion créée. */
  @Output() fusionne = new EventEmitter<AgiosResponseDto>();

  private readonly agiosService = inject(AgiosService);

  groupes: AgiosFusionCandidatDto[] = [];
  chargement = false;
  erreur = false;
  fusionEnCours = false;
  /** Groupe affiché à droite. */
  groupe: AgiosFusionCandidatDto | null = null;
  /** Agios cochés du groupe affiché. */
  coches = new Set<number>();

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['visible'] && this.visible) this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = false;
    this.agiosService.getCandidatsFusion().subscribe({
      next: groupes => {
        this.groupes = groupes;
        this.chargement = false;
        this.choisir(groupes[0] ?? null);
      },
      error: () => {
        this.chargement = false;
        this.erreur = true;
      },
    });
  }

  choisir(groupe: AgiosFusionCandidatDto | null): void {
    this.groupe = groupe;
    this.coches = new Set(groupe?.agios.map(a => a.id) ?? []);
  }

  basculer(agios: AgiosResponseDto): void {
    if (this.coches.has(agios.id)) this.coches.delete(agios.id);
    else this.coches.add(agios.id);
  }

  get totalCoche(): number {
    return (this.groupe?.agios ?? []).filter(a => this.coches.has(a.id)).reduce((s, a) => s + (a.montantCalcule ?? 0), 0);
  }

  fusionner(): void {
    if (!this.groupe || this.coches.size < 2 || this.fusionEnCours) return;
    this.fusionEnCours = true;
    this.agiosService.fusionner([...this.coches]).subscribe({
      next: fusion => {
        this.fusionEnCours = false;
        this.fusionne.emit(fusion);
        this.fermer();
      },
      // Le message d'erreur du serveur est affiché par l'intercepteur ; la liste est relue (un agios a pu changer).
      error: () => {
        this.fusionEnCours = false;
        this.charger();
      },
    });
  }

  fermer(): void {
    this.visibleChange.emit(false);
  }

  titre(g: AgiosFusionCandidatDto): string {
    return `${this.libelleType(g.typeAgios)} · ${this.periode(g)}`;
  }

  libelleType(type: TypeAgios): string {
    return TypeAgiosLabels[type] ?? type;
  }

  periode(g: { periodicite: string; periodeNumero: number; annee: number }): string {
    return g.periodicite === 'MENSUEL'
      ? `${String(g.periodeNumero).padStart(2, '0')}/${g.annee}`
      : `T${g.periodeNumero} ${g.annee}`;
  }

  estChoisi(g: AgiosFusionCandidatDto): boolean {
    return !!this.groupe && this.groupe.banqueId === g.banqueId && this.groupe.typeAgios === g.typeAgios
      && this.groupe.annee === g.annee && this.groupe.periodeNumero === g.periodeNumero;
  }
}
