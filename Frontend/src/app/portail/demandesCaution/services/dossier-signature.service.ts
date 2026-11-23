import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap, tap } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { enregistrerFichier } from '../enregistrer-fichier';
import { AffectationBanque, ApercuCourrier, DisponibiliteLigne, DossierSignature, EnvoiEmailBanque } from '../dtos/dossier-signature.dto';

/** Circuit des demandes après leur enregistrement : document de signature, scans, banques et courriers. */
@Injectable({ providedIn: 'root' })
export class DossierSignatureService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}dossiers-signature`;

  /** Ouvre (ou retrouve) le document qui regroupe ces demandes « À signer DT ». */
  ouvrir(demandeIds: number[]): Observable<DossierSignature> {
    return this.http.post<DossierSignature>(this.apiUrl, { demandeIds });
  }

  /**
   * Ouvre le document de signature de ces demandes, puis télécharge son PDF (généré par le serveur : tableau des cautions
   * pour plusieurs demandes, formulaire détaillé pour une seule).
   */
  ouvrirEtTelecharger(demandeIds: number[]): Observable<DossierSignature> {
    return this.ouvrir(demandeIds).pipe(
      switchMap(dossier => this.telechargerDocument(dossier.id).pipe(tap(pdf => enregistrerFichier(pdf, `demandes-caution-${dossier.id}.pdf`)), switchMap(() => [dossier]))),
    );
  }

  /** PDF du document interne à faire signer, généré par le serveur. */
  telechargerDocument(id: number): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/${id}/document`, { responseType: 'blob' });
  }

  consulter(id: number): Observable<DossierSignature> {
    return this.http.get<DossierSignature>(`${this.apiUrl}/${id}`);
  }

  dissoudre(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  deposerScanDt(id: number, fichier: File): Observable<DossierSignature> {
    return this.http.post<DossierSignature>(`${this.apiUrl}/${id}/scan-dt`, this.formulaire(fichier));
  }

  deposerScanSigne(id: number, fichier: File): Observable<DossierSignature> {
    return this.http.post<DossierSignature>(`${this.apiUrl}/${id}/scan-signe`, this.formulaire(fichier));
  }

  telechargerScanDt(id: number): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/${id}/scan-dt`, { responseType: 'blob' });
  }

  telechargerScanSigne(id: number): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/${id}/scan-signe`, { responseType: 'blob' });
  }

  enregistrerBanques(id: number, affectations: AffectationBanque[]): Observable<DossierSignature> {
    return this.http.put<DossierSignature>(`${this.apiUrl}/${id}/banques`, { affectations });
  }

  /** Plafond, encours et disponible des lignes pour les banques proposées ; n'enregistre rien. */
  disponibilites(id: number, affectations: AffectationBanque[]): Observable<DisponibiliteLigne[]> {
    return this.http.post<DisponibiliteLigne[]>(`${this.apiUrl}/${id}/disponibilites`, { affectations });
  }

  apercuCourrier(id: number, demandeId: number): Observable<ApercuCourrier> {
    return this.http.get<ApercuCourrier>(`${this.apiUrl}/${id}/courriers/${demandeId}`);
  }

  envoyerCourrier(id: number, demandeId: number, destinataires: string, copies: string): Observable<EnvoiEmailBanque> {
    return this.http.post<EnvoiEmailBanque>(`${this.apiUrl}/${id}/courriers/${demandeId}`, { destinataires, copies });
  }

  private formulaire(fichier: File): FormData {
    const form = new FormData();
    form.append('fichier', fichier, fichier.name);
    return form;
  }
}
