import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../../environments/environment';
import { avecColonnes, FormatExport } from '../../../global/shared-components/export-liste/export-liste.component';
import { EndettementLeasing, PeriodeEndettement } from '../dtos/endettement-leasing';

@Injectable({ providedIn: 'root' })
export class EndettementLeasingService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}endettement-leasing`;

  calculer(periode: PeriodeEndettement): Observable<EndettementLeasing> {
    return this.http.get<EndettementLeasing>(this.apiUrl, { params: EndettementLeasingService.params(periode) });
  }

  /** Exporte en PDF ou en Excel le tableau de la période, avec les colonnes choisies. */
  exporter(format: FormatExport, periode: PeriodeEndettement, colonnes: string[]): Observable<Blob> {
    const params = avecColonnes(EndettementLeasingService.params(periode), colonnes);
    return this.http.get(`${this.apiUrl}/export/${format}`, { params, responseType: 'blob' });
  }

  private static params({ anneeDebut, anneeFin }: PeriodeEndettement): HttpParams {
    return new HttpParams().set('anneeDebut', anneeDebut).set('anneeFin', anneeFin);
  }
}
