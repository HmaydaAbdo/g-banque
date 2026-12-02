import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { PageResponse } from '../../global/types/PageResponse';
import {
  RemboursementCreditSpotRequestDto,
  RemboursementCreditSpotResponseDto,
  RemboursementCreditSpotSearchDto,
} from '../dtos/remboursement-credit-spot.dtos';
import { avecColonnes, FormatExport } from '../../global/shared-components/export-liste/export-liste.component';

@Injectable({ providedIn: 'root' })
export class RemboursementCreditSpotService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}remboursements-credit-spot`;

  creer(dto: RemboursementCreditSpotRequestDto): Observable<RemboursementCreditSpotResponseDto> {
    return this.http.post<RemboursementCreditSpotResponseDto>(this.apiUrl, dto);
  }

  getById(id: number): Observable<RemboursementCreditSpotResponseDto> {
    return this.http.get<RemboursementCreditSpotResponseDto>(`${this.apiUrl}/${id}`);
  }

  rechercher(criteres: RemboursementCreditSpotSearchDto, page = 0, size = 10, sort = 'id,desc'):
    Observable<PageResponse<RemboursementCreditSpotResponseDto>> {
    const params = new HttpParams().set('page', page).set('size', size).set('sort', sort);
    return this.http.post<PageResponse<RemboursementCreditSpotResponseDto>>(`${this.apiUrl}/search`, criteres, { params });
  }

  modifier(id: number, dto: RemboursementCreditSpotRequestDto): Observable<RemboursementCreditSpotResponseDto> {
    return this.http.put<RemboursementCreditSpotResponseDto>(`${this.apiUrl}/${id}`, dto);
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /** Exporte en PDF ou en Excel les lignes correspondant aux filtres, avec les colonnes choisies. */
  exporter(format: FormatExport, criteres: RemboursementCreditSpotSearchDto, colonnes: string[]): Observable<Blob> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(criteres)) {
      if (valeur !== undefined && valeur !== null && valeur !== '') params = params.set(cle, String(valeur));
    }
    return this.http.get(`${this.apiUrl}/export/${format}`, { params: avecColonnes(params, colonnes), responseType: 'blob' });
  }
}
