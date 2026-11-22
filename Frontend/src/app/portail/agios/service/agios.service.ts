import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';

import { AgiosRequestDto } from '../dtos/AgiosRequestDto';
import { AgiosComplementRequestDto } from '../dtos/AgiosComplementRequestDto';
import { AgiosResponseDto } from '../dtos/AgiosResponseDto';
import { AgiosSearchDto } from '../dtos/AgiosSearchDto';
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

  toggleStatus(id: number): Observable<AgiosResponseDto> {
    return this.http.patch<AgiosResponseDto>(`${this.apiUrl}/${id}/toggle-status`, {});
  }

  exportAgiosPdf(dto?: AgiosSearchDto): Observable<Blob> {
    return this.exportAgios('pdf', dto);
  }

  exportAgiosExcel(dto?: AgiosSearchDto): Observable<Blob> {
    return this.exportAgios('excel', dto);
  }

  private exportAgios(format: 'pdf' | 'excel', dto?: AgiosSearchDto): Observable<Blob> {
    let params = new HttpParams();
    if (dto) {
      if (dto.banqueId != null) params = params.set('banqueId', dto.banqueId.toString());
      if (dto.libelle) params = params.set('libelle', dto.libelle);
      if (dto.status) params = params.set('status', dto.status);
      params = this.appendDateRangeParams(params, dto);
    }
    return this.http.get(`${this.apiUrl}/export/${format}`, { params, responseType: 'blob' });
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
