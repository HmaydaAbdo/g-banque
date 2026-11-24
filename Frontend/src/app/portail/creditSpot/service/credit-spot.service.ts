import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { PageResponse } from '../../global/types/PageResponse';
import { CreditSpotRequestDto, CreditSpotResponseDto, CreditSpotSearchDto } from '../dtos/credit-spot.dtos';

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

  rechercher(criteres: CreditSpotSearchDto, page = 0, size = 10, sort = 'id,desc'): Observable<PageResponse<CreditSpotResponseDto>> {
    const params = new HttpParams().set('page', page).set('size', size).set('sort', sort);
    return this.http.post<PageResponse<CreditSpotResponseDto>>(`${this.apiUrl}/search`, criteres, { params });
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

  exporter(format: 'pdf' | 'excel', criteres: CreditSpotSearchDto): Observable<Blob> {
    let params = new HttpParams();
    if (criteres.banqueId != null) params = params.set('banqueId', criteres.banqueId);
    if (criteres.statut) params = params.set('statut', criteres.statut);
    return this.http.get(`${this.apiUrl}/export/${format}`, { params, responseType: 'blob' });
  }
}
