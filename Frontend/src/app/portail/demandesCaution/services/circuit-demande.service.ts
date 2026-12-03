import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { enregistrerFichier } from '../enregistrer-fichier';
import { DemandeCautionResponseDto } from '../dtos/demande-caution-create.dto';
import { AffectationBanque, ApercuCourrier, DisponibiliteLigne, EnvoiEmailBanque } from '../dtos/circuit-demande.dto';

/**
 * Circuit sans papier des demandes de caution : document interne imprimable à tout état, validation ou refus par la
 * Direction technique puis par la Direction financière (qui choisit la banque), courrier à la banque après la DAF.
 */
@Injectable({ providedIn: 'root' })
export class CircuitDemandeService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution`;

  /**
   * Télécharge le document interne (PDF généré par le serveur) d'une ou plusieurs demandes, à tout état : formulaire
   * détaillé pour une demande, tableau pour plusieurs. Rien n'est enregistré.
   */
  telechargerDocument(demandeIds: number[]): Observable<void> {
    const nom = demandeIds.length === 1 ? `demande-caution-DC-${demandeIds[0]}.pdf` : `demandes-caution-${demandeIds.length}.pdf`;
    return this.http.post(`${this.apiUrl}/document`, { demandeIds }, { responseType: 'blob' })
      .pipe(map(pdf => enregistrerFichier(pdf, nom)));
  }

  validerParDt(demandeIds: number[]): Observable<DemandeCautionResponseDto[]> {
    return this.http.post<DemandeCautionResponseDto[]>(`${this.apiUrl}/validation-dt`, { demandeIds });
  }

  refuserParDt(demandeIds: number[], motif: string): Observable<DemandeCautionResponseDto[]> {
    return this.http.post<DemandeCautionResponseDto[]>(`${this.apiUrl}/refus-dt`, { demandeIds, motif });
  }

  /** Plafond, encours et disponible des lignes pour les banques proposées par la DAF ; n'enregistre rien. */
  disponibilites(affectations: AffectationBanque[]): Observable<DisponibiliteLigne[]> {
    return this.http.post<DisponibiliteLigne[]>(`${this.apiUrl}/disponibilites`, { affectations });
  }

  /** La DAF valide avec la banque choisie pour chaque demande (obligatoire pour chacune). */
  validerParDaf(affectations: AffectationBanque[]): Observable<DemandeCautionResponseDto[]> {
    return this.http.post<DemandeCautionResponseDto[]>(`${this.apiUrl}/validation-daf`, { affectations });
  }

  refuserParDaf(demandeIds: number[], motif: string): Observable<DemandeCautionResponseDto[]> {
    return this.http.post<DemandeCautionResponseDto[]>(`${this.apiUrl}/refus-daf`, { demandeIds, motif });
  }

  apercuCourrier(demandeId: number): Observable<ApercuCourrier> {
    return this.http.get<ApercuCourrier>(`${this.apiUrl}/${demandeId}/courrier`);
  }

  envoyerCourrier(demandeId: number, destinataires: string, copies: string): Observable<EnvoiEmailBanque> {
    return this.http.post<EnvoiEmailBanque>(`${this.apiUrl}/${demandeId}/courrier`, { destinataires, copies });
  }
}
