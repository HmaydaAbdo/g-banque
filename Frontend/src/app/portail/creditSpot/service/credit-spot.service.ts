import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { PageResponse } from '../../global/types/PageResponse';
import {
  ConsultationEncours, CreditSpotEncoursResponseDto, CreditSpotRequestDto, CreditSpotResponseDto, CreditSpotSearchDto,
} from '../dtos/credit-spot.dtos';
import { avecColonnes, FormatExport } from '../../global/shared-components/export-liste/export-liste.component';

/** Vue prévisionnelle à aujourd'hui : la consultation par défaut (listes de choix des formulaires). */
const AUJOURDHUI_PREVISIONNEL: ConsultationEncours = { dateReference: null, payeSeulement: false };

@Injectable({ providedIn: 'root' })
export class CreditSpotService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}credits-spot`;

  creer(dto: CreditSpotRequestDto): Observable<CreditSpotResponseDto> {
    return this.http.post<CreditSpotResponseDto>(this.apiUrl, dto);
  }

  getById(id: number): Observable<CreditSpotResponseDto> {
    return this.http.get<CreditSpotResponseDto>(`${this.apiUrl}/${id}`);
  }

  rechercher(criteres: CreditSpotSearchDto, page = 0, size = 10, sort = 'id,desc',
             consultation: ConsultationEncours = AUJOURDHUI_PREVISIONNEL): Observable<PageResponse<CreditSpotResponseDto>> {
    const params = CreditSpotService.avecConsultation(
      new HttpParams().set('page', page).set('size', size).set('sort', sort), consultation);
    return this.http.post<PageResponse<CreditSpotResponseDto>>(`${this.apiUrl}/search`, criteres, { params });
  }

  /** Détail de l'encours : le crédit et les mouvements comptés à la date. */
  encours(id: number, consultation: ConsultationEncours): Observable<CreditSpotEncoursResponseDto> {
    const params = CreditSpotService.avecConsultation(new HttpParams(), consultation);
    return this.http.get<CreditSpotEncoursResponseDto>(`${this.apiUrl}/${id}/encours`, { params });
  }

  modifier(id: number, dto: CreditSpotRequestDto): Observable<CreditSpotResponseDto> {
    return this.http.put<CreditSpotResponseDto>(`${this.apiUrl}/${id}`, dto);
  }

  archiver(id: number): Observable<CreditSpotResponseDto> {
    return this.http.patch<CreditSpotResponseDto>(`${this.apiUrl}/${id}/archiver`, null);
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /** Exporte en PDF ou en Excel les crédits correspondant aux filtres et à la consultation de l'encours, avec les colonnes choisies. */
  exporter(format: FormatExport, criteres: CreditSpotSearchDto, colonnes: string[],
           consultation: ConsultationEncours = AUJOURDHUI_PREVISIONNEL): Observable<Blob> {
    let params = CreditSpotService.avecConsultation(new HttpParams(), consultation);
    if (criteres.banqueId != null) params = params.set('banqueId', criteres.banqueId);
    if (criteres.statut) params = params.set('statut', criteres.statut);
    return this.http.get(`${this.apiUrl}/export/${format}`, { params: avecColonnes(params, colonnes), responseType: 'blob' });
  }

  private static avecConsultation(params: HttpParams, consultation: ConsultationEncours): HttpParams {
    let p = params.set('payeSeulement', consultation.payeSeulement);
    if (consultation.dateReference) p = p.set('dateReference', consultation.dateReference);
    return p;
  }
}
