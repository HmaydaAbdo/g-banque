import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CautionResponseDto }      from '../dtos/CautionResponseDto';
import { CautionRequestDto }       from '../dtos/CautionRequestDto';
import { CautionSearchDto }        from '../dtos/CautionSearchDto';
import { CloturerCautionRequest }  from '../dtos/CloturerCautionRequest';
import { CloturerCautionResponse } from '../dtos/CloturerCautionResponse';
import { RouvrirCautionRequest }   from '../dtos/RouvrirCautionRequest';
import { RouvrirCautionResponse }  from '../dtos/RouvrirCautionResponse';
import { PageResponse }            from '../../global/types/PageResponse';

export interface RattrapageCommissionCautionRequest {
  annee: number;
  mois: number;
  debutMois: boolean;
  banqueIds?: number[] | null;
  lignesSelectionnees?: string[] | null;
}

export interface RattrapageCommissionCautionLine {
  cautionId: number;
  numeroCaution: string;
  banqueId: number;
  banque: string;
  typeCommission: string;
  dateEmission: string;
  periodeCouverte: string;
  montant: number;
  statut: 'A_GENERER' | 'DEJA_PRESENTE' | 'ORIGINE_HISTORIQUE_A_CONTROLER' | 'GENEREE';
  detail: string | null;
}

export interface RattrapageCommissionCautionResult {
  moisReference: string;
  debutMois: boolean;
  candidates: number;
  generees: number;
  dejaPresentees: number;
  commissionsSansProvenanceAControler: number;
  cautionsInactivesNonAnalysees: number;
  lignes: RattrapageCommissionCautionLine[];
}

/**
 * Service HTTP + état réactif pour le module Caution.
 *
 * Principe : BehaviorSubject privé → mutation interne uniquement.
 *            Observable public    → les composants lisent en lecture seule.
 *
 * Pas de store séparé — tout est centralisé ici pour garder
 * la cohérence sans couche supplémentaire.
 */
@Injectable({ providedIn: 'root' })
export class CautionService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl = `${environment.apiUrl}cautions`;

  previewCommissionCatchUp(request: RattrapageCommissionCautionRequest): Observable<RattrapageCommissionCautionResult> {
    return this.http.post<RattrapageCommissionCautionResult>(
      `${this.apiUrl}/generer-commissions/rattrapage/preview`, request);
  }

  runCommissionCatchUp(request: RattrapageCommissionCautionRequest): Observable<RattrapageCommissionCautionResult> {
    return this.http.post<RattrapageCommissionCautionResult>(
      `${this.apiUrl}/generer-commissions/rattrapage`, request);
  }

  // ── État réactif ──────────────────────────────────────────────────────────

  private readonly _cautions        = new BehaviorSubject<CautionResponseDto[]>([]);
  private readonly _totalElements   = new BehaviorSubject<number>(0);
  private readonly _loading         = new BehaviorSubject<boolean>(false);
  private readonly _selected        = new BehaviorSubject<CautionResponseDto | null>(null);

  readonly cautions$      = this._cautions.asObservable();
  readonly totalElements$ = this._totalElements.asObservable();
  readonly loading$       = this._loading.asObservable();
  readonly selected$      = this._selected.asObservable();

  // ── Mutations d'état ──────────────────────────────────────────────────────

  /** Remplace la liste complète (résultat d'une recherche paginée). */
  set(data: CautionResponseDto[]): void {
    this._cautions.next(data);
  }

  /** Met à jour le total d'éléments (pour le paginator). */
  setTotal(total: number): void {
    this._totalElements.next(total);
  }

  /** Active / désactive l'indicateur de chargement. */
  setLoading(loading: boolean): void {
    this._loading.next(loading);
  }

  /** Sélectionne la caution courante (pour édition ou détail). */
  selectCaution(caution: CautionResponseDto | null): void {
    this._selected.next(caution);
  }

  /**
   * Mise à jour locale immutable d'une caution après toggle ou modification.
   * Évite un rechargement complet de la liste.
   */
  updateInList(updated: CautionResponseDto): void {
    this._cautions.next(
      this._cautions.getValue().map(c => c.id === updated.id ? updated : c)
    );
  }

  /** Suppression locale d'une caution après hard-delete confirmé. */
  removeFromList(id: number): void {
    this._cautions.next(this._cautions.getValue().filter(c => c.id !== id));
  }

  /** Réinitialise l'état complet. */
  clear(): void {
    this._cautions.next([]);
    this._totalElements.next(0);
    this._selected.next(null);
  }

  // ── Requêtes HTTP ─────────────────────────────────────────────────────────

  /**
   * Recherche paginée avec filtres dynamiques.
   * Seuls les critères non-null/non-undefined sont envoyés en query params.
   */
  rechercher(criteres: CautionSearchDto): Observable<PageResponse<CautionResponseDto>> {
    const params = this.buildParams(criteres);
    return this.http.get<PageResponse<CautionResponseDto>>(this.apiUrl, { params });
  }

  getById(id: number): Observable<CautionResponseDto> {
    return this.http.get<CautionResponseDto>(`${this.apiUrl}/${id}`);
  }

  creer(request: CautionRequestDto): Observable<CautionResponseDto> {
    return this.http.post<CautionResponseDto>(this.apiUrl, request);
  }

  modifier(id: number, request: CautionRequestDto): Observable<CautionResponseDto> {
    return this.http.put<CautionResponseDto>(`${this.apiUrl}/${id}`, request);
  }

  /**
   * Clôture une caution active (main levée).
   * Génère la commission de clôture selon la stratégie de la banque,
   * puis marque la caution inactive avec sa date de main levée.
   */
  cloturer(id: number, request: CloturerCautionRequest): Observable<CloturerCautionResponse> {
    return this.http.post<CloturerCautionResponse>(`${this.apiUrl}/${id}/cloturer`, request);
  }

  /** Rouvre une caution clôturée par erreur (SYSTEM_ADMIN) ; motif obligatoire. */
  rouvrir(id: number, request: RouvrirCautionRequest): Observable<RouvrirCautionResponse> {
    return this.http.post<RouvrirCautionResponse>(`${this.apiUrl}/${id}/rouvrir`, request);
  }

  /**
   * Suppression physique.
   * Le backend refuse si actif = false → 422.
   */
  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /**
   * Exporte en PDF l'intégralité des cautions correspondant aux filtres actifs
   * (mêmes critères que {@link rechercher}, sans pagination — le PDF contient tous
   * les résultats filtrés, pas seulement la page actuellement affichée).
   *
   * @param colonnes clés des colonnes à inclure dans le PDF (voir `CAUTION_EXPORT_COLUMNS`
   *                 dans `caution-list.component.ts`) ; omis ou vide = toutes les colonnes.
   */
  exportPdf(criteres: CautionSearchDto, colonnes?: string[]): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/export/pdf`, {
      params: this.buildExportParams(criteres, colonnes),
      responseType: 'blob',
    });
  }

  /**
   * Exporte en Excel (.xlsx) l'intégralité des cautions correspondant aux filtres actifs —
   * mêmes critères et mêmes colonnes que {@link exportPdf}, seul le format diffère.
   */
  exportExcel(criteres: CautionSearchDto, colonnes?: string[]): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/export/excel`, {
      params: this.buildExportParams(criteres, colonnes),
      responseType: 'blob',
    });
  }

  // ── Helpers privés ────────────────────────────────────────────────────────

  /** Construit les query params communs aux filtres (sans pagination). */
  private buildFilterParams(criteres: CautionSearchDto): HttpParams {
    let params = new HttpParams();

    if (criteres.numeroCaution)     params = params.set('numeroCaution', criteres.numeroCaution);
    if (criteres.organisme)         params = params.set('organisme',     criteres.organisme);
    if (criteres.banqueId  != null) params = params.set('banqueId',      criteres.banqueId.toString());
    if (criteres.natureId  != null) params = params.set('natureId',      criteres.natureId.toString());
    if (criteres.marcheId  != null) params = params.set('marcheId',      criteres.marcheId.toString());
    if (criteres.dateDePriseDebut)     params = params.set('dateDePriseDebut',     criteres.dateDePriseDebut);
    if (criteres.dateDePriseFin)       params = params.set('dateDePriseFin',       criteres.dateDePriseFin);
    if (criteres.dateDeMainLeveeDebut) params = params.set('dateDeMainLeveeDebut', criteres.dateDeMainLeveeDebut);
    if (criteres.dateDeMainLeveeFin)   params = params.set('dateDeMainLeveeFin',   criteres.dateDeMainLeveeFin);
    if (criteres.montant   != null) params = params.set('montant',       criteres.montant.toString());
    if (criteres.actif     != null) params = params.set('actif',         criteres.actif.toString());

    return params;
  }

  /** Construit les query params communs aux deux exports (PDF et Excel) : filtres + colonnes. */
  private buildExportParams(criteres: CautionSearchDto, colonnes?: string[]): HttpParams {
    let params = this.buildFilterParams(criteres);
    if (colonnes && colonnes.length > 0) {
      colonnes.forEach(colonne => {
        params = params.append('colonnes', colonne);
      });
    }
    return params;
  }

  private buildParams(criteres: CautionSearchDto): HttpParams {
    let params = this.buildFilterParams(criteres);

    params = params.set('page', (criteres.page ?? 0).toString());
    params = params.set('size', (criteres.size ?? 10).toString());
    params = params.set('sort', criteres.sort  ?? 'dateDePrise,desc');

    return params;
  }
}
