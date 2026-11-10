import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ModeleStandardCautionDto } from '../dtos/modele-standard-caution.dto';

@Injectable({ providedIn: 'root' })
export class ModeleStandardCautionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}demandes-caution/modeles-standards`;

  lister(): Observable<ModeleStandardCautionDto[]> {
    return this.http.get<ModeleStandardCautionDto[]>(this.apiUrl);
  }

  enregistrer(banqueId: number, fichier: File): Observable<ModeleStandardCautionDto> {
    const form = new FormData();
    form.append('banqueId', banqueId.toString());
    form.append('fichier', fichier, fichier.name);
    return this.http.post<ModeleStandardCautionDto>(this.apiUrl, form);
  }

  remplacer(id: number, fichier: File): Observable<ModeleStandardCautionDto> {
    const form = new FormData();
    form.append('fichier', fichier, fichier.name);
    return this.http.put<ModeleStandardCautionDto>(`${this.apiUrl}/${id}`, form);
  }

  telecharger(id: number): Observable<Blob> {
    return this.http.get(`${this.apiUrl}/${id}/fichier`, { responseType: 'blob' });
  }
}
