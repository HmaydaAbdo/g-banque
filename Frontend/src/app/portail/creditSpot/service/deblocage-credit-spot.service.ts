import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { PageResponse } from '../../global/types/PageResponse';
import {
  DeblocageCreditSpotRequestDto,
  DeblocageCreditSpotResponseDto,
  DeblocageCreditSpotSearchDto,
} from '../dtos/deblocage-credit-spot.dtos';
import { avecColonnes, FormatExport } from '../../global/shared-components/export-liste/export-liste.component';

@Injectable({ providedIn: 'root' })
export class DeblocageCreditSpotService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}deblocages-credit-spot`;

  creer(dto: DeblocageCreditSpotRequestDto): Observable<DeblocageCreditSpotResponseDto> {
    return this.http.post<DeblocageCreditSpotResponseDto>(this.apiUrl, dto);
  }

  getById(id: number): Observable<DeblocageCreditSpotResponseDto> {
    return this.http.get<DeblocageCreditSpotResponseDto>(`${this.apiUrl}/${id}`);
  }

  rechercher(criteres: DeblocageCreditSpotSearchDto, page = 0, size = 10, sort = 'id,desc'):
    Observable<PageResponse<DeblocageCreditSpotResponseDto>> {
    const params = new HttpParams().set('page', page).set('size', size).set('sort', sort);
    return this.http.post<PageResponse<DeblocageCreditSpotResponseDto>>(`${this.apiUrl}/search`, criteres, { params });
  }

  modifier(id: number, dto: DeblocageCreditSpotRequestDto): Observable<DeblocageCreditSpotResponseDto> {
    return this.http.put<DeblocageCreditSpotResponseDto>(`${this.apiUrl}/${id}`, dto);
  }

  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /** Exporte en PDF ou en Excel les lignes correspondant aux filtres, avec les colonnes choisies. */
  exporter(format: FormatExport, criteres: DeblocageCreditSpotSearchDto, colonnes: string[]): Observable<Blob> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(criteres)) {
      if (valeur !== undefined && valeur !== null && valeur !== '') params = params.set(cle, String(valeur));
    }
    return this.http.get(`${this.apiUrl}/export/${format}`, { params: avecColonnes(params, colonnes), responseType: 'blob' });
  }
}
