import { Component, OnInit, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AIDES_STATUT, LIBELLES_STATUT, STATUTS_DU_CIRCUIT, StatutDemande } from '../../dtos/circuit-demande.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';

/**
 * Nombre de demandes de caution dans chaque état du circuit, affiché sur les tableaux de bord Marchés (une carte par
 * état, GBAN-86) et Finance (un bandeau d'une ligne, sous la barre d'outils, pour laisser la place aux cartes banques).
 * Chaque carte ou pastille ouvre la liste des demandes filtrée sur son état.
 */
@Component({
  selector: 'app-indicateurs-demandes-caution',
  standalone: true,
  imports: [RouterLink],
  template: `
    @if (variante() === 'cartes') {
    <section class="indicateurs" aria-labelledby="indicateurs-titre">
      <header class="entete">
        <h2 id="indicateurs-titre">Demandes de caution</h2>
        <a routerLink="/portail/demandes-caution">Voir toutes les demandes</a>
      </header>
      @if (erreur) {
        <div class="erreur" role="alert">
          <span>Les indicateurs des demandes n’ont pas pu être chargés.</span>
          <button type="button" (click)="charger()"><i class="pi pi-refresh" aria-hidden="true"></i> Réessayer</button>
        </div>
      } @else {
        <div class="cartes" [attr.aria-busy]="chargement">
          @for (statut of statuts; track statut) {
            <a class="carte" [routerLink]="'/portail/demandes-caution'" [queryParams]="{ statut }"
               [attr.aria-label]="libelles[statut] + ' : ' + (chargement ? 'chargement' : compteurs[statut]) + ' demande(s)'">
              <span class="nombre">{{ chargement ? '…' : compteurs[statut] }}</span>
              <span class="texte"><strong>{{ libelles[statut] }}</strong><small>{{ aides[statut] }}</small></span>
            </a>
          }
        </div>
      }
    </section>
    } @else {
    <nav class="bandeau" aria-label="Demandes de caution par état">
      <a class="titre" routerLink="/portail/demandes-caution"><i class="pi pi-file-edit" aria-hidden="true"></i> Demandes de caution</a>
      @if (erreur) {
        <span class="indisponible" role="alert">Indicateurs indisponibles</span>
        <button type="button" class="reessayer" (click)="charger()"><i class="pi pi-refresh" aria-hidden="true"></i> Réessayer</button>
      } @else {
        @for (statut of statuts; track statut) {
          <a class="etat" [class.vide]="!chargement && !compteurs[statut]" [routerLink]="'/portail/demandes-caution'" [queryParams]="{ statut }"
             [title]="aides[statut]"
             [attr.aria-label]="libelles[statut] + ' : ' + (chargement ? 'chargement' : compteurs[statut]) + ' demande(s)'">
            <span class="n">{{ chargement ? '…' : compteurs[statut] }}</span>{{ libelles[statut] }}</a>
        }
      }
    </nav>
    }`,
  styles: [`:host{display:block}.indicateurs{display:grid;gap:.75rem}.entete{display:flex;justify-content:space-between;align-items:baseline;gap:1rem;flex-wrap:wrap}.entete h2{margin:0;font-size:1.05rem;color:var(--text-color)}.entete a{color:var(--primary-color);font-size:.875rem;text-decoration:none}.entete a:hover{text-decoration:underline}.cartes{display:grid;grid-template-columns:repeat(auto-fit,minmax(14rem,1fr));gap:1rem}.carte{display:flex;align-items:center;gap:1rem;padding:1.25rem;background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);color:var(--text-color);text-decoration:none;transition:border-color .15s}.carte:hover,.carte:focus-visible{border-color:var(--primary-color)}.nombre{font-size:2rem;font-weight:750;color:var(--primary-color);min-width:2ch;font-variant-numeric:tabular-nums}.texte{display:grid;gap:.25rem}.texte small{color:var(--text-color-secondary)}.erreur{display:flex;align-items:center;justify-content:space-between;gap:1rem;flex-wrap:wrap;padding:1rem 1.25rem;background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);color:var(--text-color-secondary)}.erreur button{display:inline-flex;align-items:center;gap:.4rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:transparent;color:var(--text-color);padding:.5rem .9rem;font:inherit;cursor:pointer}
.bandeau{padding:.5rem .75rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);display:flex;align-items:center;gap:.375rem;flex-wrap:wrap;font-size:.8125rem}
.bandeau .titre{display:inline-flex;align-items:center;gap:.375rem;color:var(--text-color-secondary);text-decoration:none;font-weight:600;margin-right:.25rem}
.bandeau .titre:hover{color:var(--primary-color)}
.bandeau .etat{display:inline-flex;align-items:center;gap:.375rem;padding:.25rem .625rem .25rem .25rem;border:1px solid var(--surface-border);border-radius:999px;background:var(--surface-card);color:var(--text-color);text-decoration:none;white-space:nowrap;transition:border-color .15s}
.bandeau .etat:hover,.bandeau .etat:focus-visible{border-color:var(--primary-color)}
.bandeau .n{min-width:1.5rem;height:1.5rem;padding:0 .375rem;display:inline-grid;place-items:center;border-radius:999px;background:var(--primary-color);color:var(--primary-color-text);font-weight:700;font-variant-numeric:tabular-nums}
.bandeau .etat.vide{color:var(--text-color-secondary)}
.bandeau .etat.vide .n{background:var(--surface-hover);color:var(--text-color-secondary)}
.bandeau .indisponible{color:var(--text-color-secondary)}
.bandeau .reessayer{display:inline-flex;align-items:center;gap:.375rem;border:1px solid var(--surface-border);border-radius:999px;background:transparent;color:var(--text-color);padding:.25rem .75rem;font:inherit;cursor:pointer}`],
})
export class IndicateursDemandesCautionComponent implements OnInit {
  private readonly service = inject(DemandeCautionService);
  /** « cartes » : une carte par état (accueil Marchés) ; « bandeau » : une seule ligne compacte (accueil Finance). */
  readonly variante = input<'cartes' | 'bandeau'>('cartes');
  readonly statuts = STATUTS_DU_CIRCUIT;
  readonly libelles = LIBELLES_STATUT;
  readonly aides = AIDES_STATUT;
  compteurs = Object.fromEntries(STATUTS_DU_CIRCUIT.map(statut => [statut, 0])) as Record<StatutDemande, number>;
  chargement = true;
  erreur = false;

  ngOnInit(): void { this.charger(); }

  charger(): void {
    this.chargement = true;
    this.erreur = false;
    forkJoin(this.statuts.map(statut => this.service.compter(statut))).subscribe({
      next: nombres => {
        this.statuts.forEach((statut, i) => this.compteurs[statut] = nombres[i]);
        this.chargement = false;
      },
      error: () => { this.chargement = false; this.erreur = true; },
    });
  }
}
