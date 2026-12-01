import {Injectable} from '@angular/core';
import {HttpClient, HttpParams} from '@angular/common/http';
import {Observable} from 'rxjs';
import {environment} from '../../../../environments/environment';
import {PageResponse} from "../../global/types/PageResponse";
import {LcnResponseDTO} from "../dtos/LcnResponseDTO";
import {LcnSearchDTO} from "../dtos/LcnSearchDTO";
import {LcnRequestDto} from "../dtos/LcnRequestDto";

import { avecColonnes, FormatExport } from '../../global/shared-components/export-liste/export-liste.component';
@Injectable({
  providedIn: 'root'
})
export class LcnService {

  private apiUrl = `${environment.apiUrl}lcns`;

  constructor(private http: HttpClient) {
  }


  createLcn(requestDto: LcnRequestDto): Observable<LcnResponseDTO> {
    return this.http.post<LcnResponseDTO>(this.apiUrl, requestDto);
  }

  updateLcn(id: number, requestDto: LcnRequestDto): Observable<LcnResponseDTO> {
    return this.http.put<LcnResponseDTO>(`${this.apiUrl}/${id}`, requestDto);
  }

  getLcnById(id:number): Observable<LcnResponseDTO> {
    return this.http.get<LcnResponseDTO>(`${this.apiUrl}/${id}`);
  }

  deleteLcn(id: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  getDecaissementLcns(
    searchDto: LcnSearchDTO,
    page: number = 0,
    size: number = 10,
    sort: string = 'dateEmission,desc'
  ): Observable<PageResponse<LcnResponseDTO>> {

    // Initialize HttpParams with pagination and sorting info
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString())
      .set('sort', sort);

    // Append search criteria if they are present
    if (searchDto.numero) {
      params = params.set('numero', searchDto.numero);
    }
    if (searchDto.beneficiaire) {
      params = params.set('beneficiaire', searchDto.beneficiaire);
    }
    if (searchDto.nomBanque) {
      params = params.set('nomBanque', searchDto.nomBanque);
    }
    if (searchDto.statut !== undefined && searchDto.statut !== null) {
      params = params.set('statut', searchDto.statut);
    }
    params = this.appendDateRangeParams(params, searchDto);

    return this.http.get<PageResponse<LcnResponseDTO>>(this.apiUrl+"/decaissements", {params});
  }

  getEncaissementLcns(
    searchDto: LcnSearchDTO,
    page: number = 0,
    size: number = 10,
    sort: string = 'dateEmission,desc'
  ): Observable<PageResponse<LcnResponseDTO>> {
    return this.getEncaissementLikeLcns('encaissements', searchDto, page, size, sort);
  }

  getEscompteLcns(
    searchDto: LcnSearchDTO,
    page: number = 0,
    size: number = 10,
    sort: string = 'dateEmission,desc'
  ): Observable<PageResponse<LcnResponseDTO>> {
    return this.getEncaissementLikeLcns('escomptes', searchDto, page, size, sort);
  }

  private getEncaissementLikeLcns(
    path: 'encaissements' | 'escomptes',
    searchDto: LcnSearchDTO,
    page: number,
    size: number,
    sort: string
  ): Observable<PageResponse<LcnResponseDTO>> {
    const params = this.encaissementFilterParams(searchDto)
      .set('page', page.toString())
      .set('size', size.toString())
      .set('sort', sort);
    return this.http.get<PageResponse<LcnResponseDTO>>(`${this.apiUrl}/${path}`, {params});
  }

  /** Critères de recherche communs aux LCN d'encaissement et d'escompte. */
  private encaissementFilterParams(searchDto: LcnSearchDTO): HttpParams {
    let params = new HttpParams();
    if (searchDto.numero) {
      params = params.set('numero', searchDto.numero);
    }
    if (searchDto.emetteur) {
      params = params.set('emetteur', searchDto.emetteur);
    }
    if (searchDto.montant) {
      params = params.set('montant', searchDto.montant.toString());
    }
    if (searchDto.beneficiaire) {
      params = params.set('beneficiaire', searchDto.beneficiaire);
    }
    if (searchDto.nomBanque) {
      params = params.set('nomBanque', searchDto.nomBanque);
    }
    if (searchDto.statut !== undefined && searchDto.statut !== null) {
      params = params.set('statut', searchDto.statut);
    }
    return this.appendDateRangeParams(params, searchDto);
  }

  /** Ajoute les 4 plages de dates (émission, échéance, opération, valeur) si renseignées. */
  private appendDateRangeParams(params: HttpParams, criteria: LcnSearchDTO): HttpParams {
    if (criteria.dateEmissionFrom) params = params.set('dateEmissionFrom', this.toIsoDate(criteria.dateEmissionFrom));
    if (criteria.dateEmissionTo) params = params.set('dateEmissionTo', this.toIsoDate(criteria.dateEmissionTo));
    if (criteria.dateEcheanceFrom) params = params.set('dateEcheanceFrom', this.toIsoDate(criteria.dateEcheanceFrom));
    if (criteria.dateEcheanceTo) params = params.set('dateEcheanceTo', this.toIsoDate(criteria.dateEcheanceTo));
    if (criteria.dateOperationFrom) params = params.set('dateOperationFrom', this.toIsoDate(criteria.dateOperationFrom));
    if (criteria.dateOperationTo) params = params.set('dateOperationTo', this.toIsoDate(criteria.dateOperationTo));
    if (criteria.dateValeurFrom) params = params.set('dateValeurFrom', this.toIsoDate(criteria.dateValeurFrom));
    if (criteria.dateValeurTo) params = params.set('dateValeurTo', this.toIsoDate(criteria.dateValeurTo));
    return params;
  }

  /** Formate un objet Date en chaîne ISO yyyy-MM-dd pour Spring. */
  private toIsoDate(date: Date): string {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  }



  exportEncaissements(searchDto: LcnSearchDTO, format: FormatExport, colonnes: string[]): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/encaissements/export/${format}`, {params: avecColonnes(this.encaissementFilterParams(searchDto), colonnes), responseType: 'blob'});
  }

  exportEscomptes(searchDto: LcnSearchDTO, format: FormatExport, colonnes: string[]): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/escomptes/export/${format}`, {params: avecColonnes(this.encaissementFilterParams(searchDto), colonnes), responseType: 'blob'});
  }

  exportDecaissements(searchDto: LcnSearchDTO, format: FormatExport, colonnes: string[]): Observable<Blob> {
    let params = new HttpParams();
    if (searchDto.numero) {
      params = params.set('numero', searchDto.numero);
    }
    if (searchDto.beneficiaire) {
      params = params.set('beneficiaire', searchDto.beneficiaire);
    }
    if (searchDto.nomBanque) {
      params = params.set('nomBanque', searchDto.nomBanque);
    }
    if (searchDto.statut !== undefined && searchDto.statut !== null) {
      params = params.set('statut', searchDto.statut);
    }
    params = this.appendDateRangeParams(params, searchDto);
    return this.http.get(`${this.apiUrl}/decaissements/export/${format}`, { params: avecColonnes(params, colonnes), responseType: 'blob'});
  }

}
