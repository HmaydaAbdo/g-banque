import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  CourrierCautionConfigRequest,
  CourrierCautionConfigResponse,
  DelaiOuvertureRequest,
  ParametresCautionResponse,
} from '../dtos/ParametresCaution';

/** Paramètres du domaine Caution : lus par tout le module, modifiés par l'administrateur système. */
@Injectable({ providedIn: 'root' })
export class ParametresCautionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution`;

  getParametres(): Observable<ParametresCautionResponse> {
    return this.http.get<ParametresCautionResponse>(`${this.apiUrl}/parametres`);
  }

  modifierDelai(dto: DelaiOuvertureRequest): Observable<ParametresCautionResponse> {
    return this.http.put<ParametresCautionResponse>(`${this.apiUrl}/parametres/delai`, dto);
  }

  getCourrier(): Observable<CourrierCautionConfigResponse> {
    return this.http.get<CourrierCautionConfigResponse>(`${this.apiUrl}/courrier-config`);
  }

  modifierCourrier(dto: CourrierCautionConfigRequest): Observable<CourrierCautionConfigResponse> {
    return this.http.put<CourrierCautionConfigResponse>(`${this.apiUrl}/courrier-config`, dto);
  }
}
