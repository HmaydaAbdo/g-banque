import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import {
  CourrierCautionConfigRequest,
  CourrierCautionConfigResponse,
  DelaiOuvertureRequest,
  ParametresCautionResponse,
  TauxTvaCommissionRequest,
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

  /** Taux de TVA des commissions sur cautions (GBAN-83) : s'applique aux commissions calculées ensuite. */
  modifierTauxTva(dto: TauxTvaCommissionRequest): Observable<ParametresCautionResponse> {
    return this.http.put<ParametresCautionResponse>(`${this.apiUrl}/parametres/tva`, dto);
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

  /**
   * Chaque modification est enregistrée aussitôt : les jours non ouvrés des années enregistrées sont réécrits et les
   * dates souhaitées des demandes « À valider DT » recalculées (GBAN-89) ; la réponse liste celles qui ont changé.
   */
  confirmerFete(dto: ConfirmationFeteRequest): Observable<ImpactJoursFeries> {
    return this.http.put<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/confirmations`, dto);
  }

  ajouterJourFerie(dto: JourFeriePonctuelRequest): Observable<ImpactJoursFeries> {
    return this.http.post<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/ponctuels`, dto);
  }

  retirerJourFerie(id: number): Observable<ImpactJoursFeries> {
    return this.http.delete<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/ponctuels/${id}`);
  }

  reglerFetes(reglages: ReglageFeteRequest[]): Observable<ImpactJoursFeries> {
    return this.http.put<ImpactJoursFeries>(`${this.apiUrl}/jours-feries/fetes`, reglages);
  }
}
