import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { HttpParams } from '@angular/common/http';
import { environment } from '../../../../environments/environment';
import { DateSouhaiteeProposee, DemandeCautionCreateDto, DemandeCautionResponseDto } from '../dtos/demande-caution-create.dto';
import { ControleLigne, LigneLot, ResultatAnalyseImport } from '../dtos/demande-caution-import.dto';

/** Forme de la page renvoyée par le serveur (Spring Data) : le total se trouve dans `page`. */
interface PageDemandes {
  content: DemandeCautionResponseDto[];
  page: { totalElements: number };
}

@Injectable({ providedIn: 'root' })
export class DemandeCautionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution`;

  creer(dto: DemandeCautionCreateDto, exempleModele: File | null): Observable<DemandeCautionResponseDto> {
    return this.http.post<DemandeCautionResponseDto>(this.apiUrl, this.formulaire(dto, exempleModele));
  }

  /** Exemple facultatif : sans nouveau fichier, l'exemple déjà enregistré est conservé (modèle spécifique). */
  modifier(id: number, dto: DemandeCautionCreateDto, exempleModele: File | null): Observable<DemandeCautionResponseDto> {
    return this.http.put<DemandeCautionResponseDto>(`${this.apiUrl}/${id}`, this.formulaire(dto, exempleModele));
  }

  /** Date souhaitée proposée : ouverture moins le délai en jours ouvrés fixé dans les paramètres des cautions. */
  proposerDateSouhaitee(dateOuverture: string): Observable<DateSouhaiteeProposee> {
    return this.http.get<DateSouhaiteeProposee>(`${this.apiUrl}/date-souhaitee-proposee`, { params: { dateOuverture } });
  }

  /** Suppression définitive — réservée à l'administrateur système. */
  supprimer(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  private formulaire(dto: DemandeCautionCreateDto, exempleModele: File | null): FormData {
    const form = new FormData();
    form.append('demande', new Blob([JSON.stringify(dto)], { type: 'application/json' }));
    if (exempleModele) form.append('exempleModele', exempleModele, exempleModele.name);
    return form;
  }

  lister(statut: string | null = null, recherche = '', page = 0, size = 20): Observable<{ content: DemandeCautionResponseDto[]; totalElements: number }> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (statut) params = params.set('statut', statut);
    if (recherche.trim()) params = params.set('recherche', recherche.trim());
    return this.http.get<PageDemandes>(this.apiUrl, { params })
      .pipe(map(resultat => ({ content: resultat.content, totalElements: resultat.page.totalElements })));
  }

  compter(statut: string): Observable<number> {
    return this.http.get<number>(`${this.apiUrl}/compte`, { params: { statut } });
  }

  consulter(id: number): Observable<DemandeCautionResponseDto> {
    return this.http.get<DemandeCautionResponseDto>(`${this.apiUrl}/${id}`);
  }

  // ── Import en lot depuis un fichier Excel ────────────────────────────────

  /** Fichier Excel modèle, avec les noms de colonnes attendus par l'import. */
  telechargerModele(): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/lot/modele`, { responseType: 'blob' });
  }

  /** Lit et contrôle le fichier ; n'enregistre rien. */
  analyserFichier(fichier: File): Observable<ResultatAnalyseImport> {
    const form = new FormData();
    form.append('fichier', fichier, fichier.name);
    return this.http.post<ResultatAnalyseImport>(`${this.apiUrl}/lot/analyse`, form);
  }

  /** Contrôle côté serveur des lignes du lot, comme le ferait la création ; n'enregistre rien. */
  controlerLot(lignes: LigneLot[]): Observable<ControleLigne[]> {
    return this.http.post<ControleLigne[]>(`${this.apiUrl}/lot/controle`, lignes);
  }

  /** Crée toutes les demandes dans une seule transaction : tout passe, ou rien n'est enregistré. */
  creerLot(demandes: DemandeCautionCreateDto[], exemples: (File | null)[]): Observable<DemandeCautionResponseDto[]> {
    const form = new FormData();
    form.append('demandes', new Blob([JSON.stringify(demandes)], { type: 'application/json' }));
    exemples.forEach((exemple, index) => {
      if (exemple) form.append(`exemple_${index}`, exemple, exemple.name);
    });
    return this.http.post<DemandeCautionResponseDto[]>(`${this.apiUrl}/lot`, form);
  }
}
