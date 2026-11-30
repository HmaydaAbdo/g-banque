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
import {
  CalendrierJoursFeries,
  ConfirmationFeteRequest,
  ImpactJoursFeries,
  JourFeriePonctuelRequest,
  ReglageFeteRequest,
} from '../dtos/JoursFeries';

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

  /** Jours fériés d'une année et fêtes appliquées chaque année (GBAN-82). */
  getJoursFeries(annee: number): Observable<CalendrierJoursFeries> {
    return this.http.get<CalendrierJoursFeries>(`${this.apiUrl}/jours-feries`, { params: { annee } });
  }

  /** Chaque modification existe en aperçu (rien n'est enregistré) puis en version enregistrée avec recalcul. */
  confirmerFete(dto: ConfirmationFeteRequest, apercu: boolean): Observable<ImpactJoursFeries> {
    return this.http.put<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/confirmations`, dto, { params: { apercu } });
  }

  ajouterJourFerie(dto: JourFeriePonctuelRequest, apercu: boolean): Observable<ImpactJoursFeries> {
    return this.http.post<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/ponctuels`, dto, { params: { apercu } });
  }

  retirerJourFerie(id: number, apercu: boolean): Observable<ImpactJoursFeries> {
    return this.http.delete<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/ponctuels/${id}`, { params: { apercu } });
  }

  reglerFetes(reglages: ReglageFeteRequest[], apercu: boolean): Observable<ImpactJoursFeries> {
    return this.http.put<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/fetes`, reglages, { params: { apercu } });
  }
}
