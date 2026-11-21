import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { FraisArreteCompteConfigRequest } from '../dtos/FraisArreteCompteConfigRequest';
import { FraisArreteCompteConfigResponse } from '../dtos/FraisArreteCompteConfigResponse';
import { environment } from '../../../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class FraisArreteCompteConfigService {
  private http   = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}frais-bancaires/arrete-compte-config`;

  findAll(): Observable<FraisArreteCompteConfigResponse[]> {
    return this.http.get<FraisArreteCompteConfigResponse[]>(this.apiUrl);
  }

  create(dto: FraisArreteCompteConfigRequest): Observable<FraisArreteCompteConfigResponse> {
    return this.http.post<FraisArreteCompteConfigResponse>(this.apiUrl, dto);
  }

  update(id: number, dto: FraisArreteCompteConfigRequest): Observable<FraisArreteCompteConfigResponse> {
    return this.http.put<FraisArreteCompteConfigResponse>(`${this.apiUrl}/${id}`, dto);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
