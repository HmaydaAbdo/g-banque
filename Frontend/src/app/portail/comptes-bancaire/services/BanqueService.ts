import {inject, Injectable} from '@angular/core';
import {HttpClient, HttpParams} from '@angular/common/http';
import {Observable} from 'rxjs';
import {environment} from "../../../../environments/environment";
import {BanqueRequest} from "../dtos/BanqueRequest";
import {BanqueResponse} from "../dtos/BanqueResponse";
import {PageResponse} from "../../global/types/PageResponse";
import {RecapitulatifCompte} from "../../accueil/dtos/RecapitulatifCompte";
import {BanqueSearchCriteria} from "../dtos/BanqueSearchCriteria";
import {EmailsCourrierBanque} from "../dtos/EmailsCourrierBanque";
import {HORIZON_PAR_DEFAUT, HorizonPrevision} from "../../etatsDesEncours/views/lesEncours/recap/dtos/PeriodeRecap";


@Injectable({
  providedIn: 'root'
})
export class BanqueService {

  private apiUrl = `${environment.apiUrl}banques`;
  private http = inject(HttpClient);

  /**
   * Crée une nouvelle banque.
   * @param banqueRequest Les données de la banque.
   * @param logoFile Le fichier logo.
   * @returns Un Observable de BanqueResponse.
   */
  createBanque(banqueRequest: BanqueRequest, logoFile: File): Observable<BanqueResponse> {
    const formData = new FormData();
    formData.append('banque', new Blob([JSON.stringify(banqueRequest)], {type: 'application/json'}));
    formData.append('logoFile', logoFile, logoFile.name);

    return this.http.post<BanqueResponse>(this.apiUrl, formData);
  }

  /**
   * Récupère une banque par son ID.
   * @param id L'ID de la banque.
   * @returns Un Observable de BanqueResponse.
   */
  getBanqueById(id: number): Observable<BanqueResponse> {
    return this.http.get<BanqueResponse>(`${this.apiUrl}/${id}`);
  }

  /**
   * Récupère toutes les banques avec recherche, pagination et tri.
   * @param criteria Les critères de recherche.
   * @param page Le numéro de page (0-indexed).
   * @param size Le nombre d'éléments par page.
   * @param sort La chaîne de tri (ex: "nom,asc").
   * @returns Un Observable de PageResponse<BanqueResponse>.
   */
  getAllBanques(
    criteria: BanqueSearchCriteria,
    page: number = 0,
    size: number = 10,
    sort: string = 'id,asc'
  ): Observable<PageResponse<BanqueResponse>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString())
      .set('sort', sort);

    // Ajouter les critères de recherche si présents
    if (criteria.nom) {
      params = params.set('nom', criteria.nom);
    }
    if (criteria.numeroDeCompte) {
      params = params.set('numeroDeCompte', criteria.numeroDeCompte);
    }
    return this.http.get<PageResponse<BanqueResponse>>(this.apiUrl, {params});
  }

  /**
   * Met à jour une banque existante.
   * @param id L'ID de la banque à mettre à jour.
   * @param banqueRequest Les données de la banque mises à jour.
   * @param logoFile Le nouveau fichier logo (optionnel).
   * @returns Un Observable de BanqueResponse.
   */
  updateBanque(id: number, banqueRequest: BanqueRequest, logoFile: File | null): Observable<BanqueResponse> {
    const formData = new FormData();
    formData.append('banque', new Blob([JSON.stringify(banqueRequest)], {type: 'application/json'}));

    if (logoFile) { // Envoyer le fichier uniquement s'il est fourni
      formData.append('logoFile', logoFile, logoFile.name);
    }

    return this.http.put<BanqueResponse>(`${this.apiUrl}/${id}`, formData);
  }

  /**
   * Supprime une banque par son ID.
   * @param id L'ID de la banque à supprimer.
   * @returns Un Observable<void>.
   */
  deleteBanque(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /**
   * Récupère les informations récapitulatives des banques pour le composant d'accueil.
   * @param periode horizon de la projection (fin de mois par défaut, ou fin de trimestre)
   * @returns Un Observable d'un tableau de RecapitulatifCompte.
   */
  getAccueilBankInfo(periode: HorizonPrevision = HORIZON_PAR_DEFAUT): Observable<RecapitulatifCompte[]> {
    const params = new HttpParams().set('periode', periode);
    return this.http.get<RecapitulatifCompte[]>(`${this.apiUrl}/accueil-info`, { params });
  }


  /**
   * Récupère les informations récapitulatives d'une banque spécifique pour le composant d'accueil.
   * @param banqueId ID de la banque
   * @returns Un Observable de RecapitulatifCompte
   */
  getAccueilBankInfoById(banqueId: number): Observable<RecapitulatifCompte> {
    return this.http.get<RecapitulatifCompte>(`${this.apiUrl}/accueil-info/${banqueId}`);
  }

  /** Adresses du courrier des demandes de caution de chaque banque (« Les Cautions › Paramètres », onglet Courrier aux banques). */
  listerEmailsCourrier(): Observable<EmailsCourrierBanque[]> {
    return this.http.get<EmailsCourrierBanque[]>(`${this.apiUrl}/emails-courrier`);
  }

  /** Remplace les adresses du courrier d'une banque ; une saisie vide les efface. Réservé à Finance et à l'administrateur. */
  modifierEmailsCourrier(banqueId: number, emailsCourrier: string): Observable<EmailsCourrierBanque> {
    return this.http.put<EmailsCourrierBanque>(`${this.apiUrl}/${banqueId}/emails-courrier`, { emailsCourrier });
  }

  /** Règle si la banque exige une demande de caution remplie à la main puis scannée (GBAN-96). Réservé à l'administrateur système. */
  modifierDemandeManuscrite(banqueId: number, demandeManuscrite: boolean): Observable<EmailsCourrierBanque> {
    return this.http.put<EmailsCourrierBanque>(`${this.apiUrl}/${banqueId}/demande-manuscrite`, { demandeManuscrite });
  }
}
