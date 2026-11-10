import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { HttpParams } from '@angular/common/http';
import { environment } from '../../../../environments/environment';
import { DemandeCautionCreateDto, DemandeCautionResponseDto } from '../dtos/demande-caution-create.dto';

@Injectable({ providedIn: 'root' })
export class DemandeCautionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution`;

  creer(dto: DemandeCautionCreateDto, exempleModele: File | null): Observable<DemandeCautionResponseDto> {
    const form = new FormData();
    form.append('demande', new Blob([JSON.stringify(dto)], { type: 'application/json' }));
    if (exempleModele) form.append('exempleModele', exempleModele, exempleModele.name);
    return this.http.post<DemandeCautionResponseDto>(this.apiUrl, form);
  }

  lister(statut: string | null = null, recherche = '', page = 0, size = 20): Observable<{ content: DemandeCautionResponseDto[]; totalElements: number }> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (statut) params = params.set('statut', statut);
    if (recherche.trim()) params = params.set('recherche', recherche.trim());
    return this.http.get<{ content: DemandeCautionResponseDto[]; totalElements: number }>(this.apiUrl, { params });
  }

  compter(statut: string): Observable<number> {
    return this.http.get<number>(`${this.apiUrl}/compte`, { params: { statut } });
  }

  consulter(id: number): Observable<DemandeCautionResponseDto> {
    return this.http.get<DemandeCautionResponseDto>(`${this.apiUrl}/${id}`);
  }
}
