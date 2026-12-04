import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { avecColonnes, FormatExport } from '../../global/shared-components/export-liste/export-liste.component';

import { AgiosRequestDto } from '../dtos/AgiosRequestDto';
import { AgiosComplementRequestDto } from '../dtos/AgiosComplementRequestDto';
import { AgiosResponseDto } from '../dtos/AgiosResponseDto';
import { AgiosSearchDto } from '../dtos/AgiosSearchDto';
import { AgiosFusionCandidatDto } from '../dtos/AgiosFusionCandidatDto';
import { AgiosFicheCalculResponseDto } from '../dtos/AgiosFicheCalculResponseDto';
import { AgiosJournalierResponseDto } from '../dtos/AgiosJournalierResponseDto';
import { PageResponse } from '../../global/types/PageResponse';
import { toLocalDateString } from '../../global/types/date.utils';

@Injectable({
  providedIn: 'root'
})
export class AgiosService {

  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}agios`;

  /** Relance le calcul des agios (même calcul que celui de nuit) : période courante et périodes passées de l'année. */
  recalculer(): Observable<string> {
    return this.http.post(`${this.apiUrl}/calcul/recalculer`, null, { responseType: 'text' });
  }

  /** Ajoute un complément (débit supplémentaire de la banque) à un agios déjà facturé. */
  creerComplement(principalId: number, dto: AgiosComplementRequestDto): Observable<AgiosResponseDto> {
    return this.http.post<AgiosResponseDto>(`${this.apiUrl}/${principalId}/complements`, dto);
  }

  /** Compléments d'un agios principal, du plus ancien au plus récent. */
  getComplements(principalId: number): Observable<AgiosResponseDto[]> {
    return this.http.get<AgiosResponseDto[]>(`${this.apiUrl}/${principalId}/complements`);
  }

  /** Fusionne des agios de marché à payer de la même banque, du même type et de la même période (GBAN-93). */
  fusionner(agiosIds: number[]): Observable<AgiosResponseDto> {
    return this.http.post<AgiosResponseDto>(`${this.apiUrl}/fusions`, { agiosIds });
  }

  /** Groupes d'agios de marché fusionnables (même banque, même type, même période, au moins deux). */
  getCandidatsFusion(): Observable<AgiosFusionCandidatDto[]> {
    return this.http.get<AgiosFusionCandidatDto[]>(`${this.apiUrl}/fusions/candidats`);
  }

  /** Défusionne une fusion à payer : ses agios de marché redeviennent indépendants. */
  defusionner(groupeId: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${groupeId}/fusion`);
  }

  /** Agios de marché d'une fusion, par numéro de marché. */
  getMembres(groupeId: number): Observable<AgiosResponseDto[]> {
    return this.http.get<AgiosResponseDto[]>(`${this.apiUrl}/${groupeId}/membres`);
  }

  getById(id: number): Observable<AgiosResponseDto> {
    return this.http.get<AgiosResponseDto>(`${this.apiUrl}/${id}`);
  }

  /** Détail journalier porté par l'agios (vide pour un agios sans calcul journalier). */
  getDetailJournalier(id: number): Observable<AgiosJournalierResponseDto[]> {
    return this.http.get<AgiosJournalierResponseDto[]>(`${this.apiUrl}/${id}/journalier`);
  }

  /** Fiche de calcul d'un agios sur LCN ou sur remboursement (période couverte, jours, formule). */
  getFicheCalcul(id: number): Observable<AgiosFicheCalculResponseDto> {
    return this.http.get<AgiosFicheCalculResponseDto>(`${this.apiUrl}/${id}/fiche-calcul`);
  }

  searchAgios(
    dto: AgiosSearchDto,
    page = 0,
    size = 10,
    sort = 'dateEmission,desc'
  ): Observable<PageResponse<AgiosResponseDto>> {
    const params = new HttpParams()
      .set('page', page)
      .set('size', size)
      .set('sort', sort);
    return this.http.post<PageResponse<AgiosResponseDto>>(`${this.apiUrl}/search`, this.toSearchPayload(dto), { params });
  }

  /**
   * Convertit les champs {@code Date} de {@link AgiosSearchDto} en chaînes `yyyy-MM-dd` avant
   * envoi en corps JSON — un objet {@code Date} sérialisé nativement produit un datetime ISO
   * complet que {@code LocalDate} côté backend ne sait pas parser.
   */
  private toSearchPayload(dto: AgiosSearchDto): any {
    return {
      ...dto,
      dateEmissionDebut: toLocalDateString(dto.dateEmissionDebut),
      dateEmissionFin: toLocalDateString(dto.dateEmissionFin),
      dateOperationDebut: toLocalDateString(dto.dateOperationDebut),
      dateOperationFin: toLocalDateString(dto.dateOperationFin),
      dateValeurDebut: toLocalDateString(dto.dateValeurDebut),
      dateValeurFin: toLocalDateString(dto.dateValeurFin),
    };
  }

  updateAgios(id: number, dto: AgiosRequestDto): Observable<AgiosResponseDto> {
    return this.http.put<AgiosResponseDto>(`${this.apiUrl}/${id}`, dto);
  }

  deleteAgios(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /** Exporte en PDF ou en Excel les agios correspondant aux filtres (sans pagination), avec les colonnes choisies. */
  exporter(dto: AgiosSearchDto | undefined, format: FormatExport, colonnes: string[]): Observable<Blob> {
    let params = new HttpParams();
    if (dto) {
      if (dto.banqueId != null) params = params.set('banqueId', dto.banqueId.toString());
      if (dto.libelle) params = params.set('libelle', dto.libelle);
      if (dto.status) params = params.set('status', dto.status);
      if (dto.marcheId != null) params = params.set('marcheId', dto.marcheId.toString());
      if (dto.typeAgios) params = params.set('typeAgios', dto.typeAgios);
      params = this.appendDateRangeParams(params, dto);
    }
    return this.http.get(`${this.apiUrl}/export/${format}`, { params: avecColonnes(params, colonnes), responseType: 'blob' });
  }

  /** Ajoute les 3 plages de dates (émission, opération, valeur) si renseignées. */
  private appendDateRangeParams(params: HttpParams, dto: AgiosSearchDto): HttpParams {
    if (dto.dateEmissionDebut) {
      params = params.set('dateEmissionDebut', toLocalDateString(dto.dateEmissionDebut)!);
    }
    if (dto.dateEmissionFin) {
      params = params.set('dateEmissionFin', toLocalDateString(dto.dateEmissionFin)!);
    }
    if (dto.dateOperationDebut) {
      params = params.set('dateOperationDebut', toLocalDateString(dto.dateOperationDebut)!);
    }
    if (dto.dateOperationFin) {
      params = params.set('dateOperationFin', toLocalDateString(dto.dateOperationFin)!);
    }
    if (dto.dateValeurDebut) {
      params = params.set('dateValeurDebut', toLocalDateString(dto.dateValeurDebut)!);
    }
    if (dto.dateValeurFin) {
      params = params.set('dateValeurFin', toLocalDateString(dto.dateValeurFin)!);
    }
    return params;
  }
}
