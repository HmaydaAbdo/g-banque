import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CourrierCautionConfigRequest, CourrierCautionConfigResponse } from '../dtos/CourrierCautionConfig';
import { environment } from '../../../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class CourrierCautionConfigService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution/courrier-config`;

  getConfig(): Observable<CourrierCautionConfigResponse> {
    return this.http.get<CourrierCautionConfigResponse>(this.apiUrl);
  }

  update(dto: CourrierCautionConfigRequest): Observable<CourrierCautionConfigResponse> {
    return this.http.put<CourrierCautionConfigResponse>(this.apiUrl, dto);
  }
}
