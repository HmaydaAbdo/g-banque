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

  /** Formulaire vierge de la banque choisie (modèle standard du référentiel, non modifié), à imprimer et remplir à la main. */
  telechargerFormulaireBanque(demandeId: number): Observable<void> {
    return this.telecharger(`${this.apiUrl}/${demandeId}/formulaire-banque`, `formulaire-banque-DC-${demandeId}`);
  }

  telechargerDemandeSignee(demandeId: number, nomFichier: string): Observable<void> {
    return this.telecharger(`${this.apiUrl}/${demandeId}/demande-signee`, nomFichier);
  }

  /** Joint (ou remplace) le scan de la demande signée : un fichier PDF ou Word de 10 Mo au plus. */
  joindreDemandeSignee(demandeId: number, fichier: File): Observable<DemandeCautionResponseDto> {
    const donnees = new FormData();
    donnees.append('fichier', fichier);
    return this.http.post<DemandeCautionResponseDto>(`${this.apiUrl}/${demandeId}/demande-signee`, donnees);
  }

  retirerDemandeSignee(demandeId: number): Observable<DemandeCautionResponseDto> {
    return this.http.delete<DemandeCautionResponseDto>(`${this.apiUrl}/${demandeId}/demande-signee`);
  }

  /** Enregistre le fichier reçu sous le nom donné par le serveur (en-tête Content-Disposition), à défaut sous le nom de repli. */
  private telecharger(url: string, nomDeRepli: string): Observable<void> {
    return this.http.get(url, { responseType: 'blob', observe: 'response' }).pipe(map(reponse => {
      const entete = reponse.headers.get('Content-Disposition') ?? '';
      const etendu = /filename\*=UTF-8''([^;]+)/i.exec(entete)?.[1];
      const simple = /filename="?([^";]+)"?/i.exec(entete)?.[1];
      enregistrerFichier(reponse.body as Blob, etendu ? decodeURIComponent(etendu) : (simple ?? nomDeRepli));
    }));
  }

  apercuCourrier(demandeId: number): Observable<ApercuCourrier> {
    return this.http.get<ApercuCourrier>(`${this.apiUrl}/${demandeId}/courrier`);
  }

  envoyerCourrier(demandeId: number, destinataires: string, copies: string): Observable<EnvoiEmailBanque> {
    return this.http.post<EnvoiEmailBanque>(`${this.apiUrl}/${demandeId}/courrier`, { destinataires, copies });
  }
}
