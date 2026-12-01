import { TestBed } from '@angular/core/testing';
import { HttpParams } from '@angular/common/http';
import { Observable, Subject } from 'rxjs';

import { avecColonnes, ExportListeComponent, FormatExport } from './export-liste.component';
import { testProviders } from '../../../../../testing/test-providers';

describe('ExportListeComponent', () => {
  const colonnes = [
    { cle: 'numero', libelle: 'N°' },
    { cle: 'montant', libelle: 'Montant' },
    { cle: 'statut', libelle: 'Statut' },
  ];

  let appels: { format: FormatExport; colonnes: string[] }[];
  let reponse: Subject<Blob>;

  function creer(): ExportListeComponent {
    TestBed.configureTestingModule({ providers: testProviders, imports: [ExportListeComponent] });
    const fixture = TestBed.createComponent(ExportListeComponent);
    const c = fixture.componentInstance;
    appels = [];
    reponse = new Subject<Blob>();
    c.colonnes = colonnes;
    c.nomFichier = 'essai';
    c.exporter = (format, cols): Observable<Blob> => {
      appels.push({ format, colonnes: cols });
      return reponse;
    };
    c.ngOnChanges();
    fixture.detectChanges();
    return c;
  }

  it('propose le PDF et toutes les colonnes cochées par défaut', () => {
    const c = creer();
    expect(c.format.value).toBe('pdf');
    expect(c.nombreCochees).toBe(3);
    expect(c.toutesCochees).toBeTrue();
  });

  it("n'envoie que les colonnes cochées, dans l'ordre du catalogue, et le format choisi", () => {
    const c = creer();
    spyOn(c.panneau, 'hide');
    c.cases.at(0).setValue(false);
    c.format.setValue('excel');
    c.lancer();
    expect(appels).toEqual([{ format: 'excel', colonnes: ['montant', 'statut'] }]);
    expect(c.exportEnCours).toBeTrue();
  });

  it("ne lance rien quand aucune colonne n'est cochée", () => {
    const c = creer();
    c.toutCocher(false);
    c.lancer();
    expect(appels.length).toBe(0);
    expect(c.nombreCochees).toBe(0);
  });

  it('arrête le chargement sur erreur (le message vient de l’intercepteur)', () => {
    const c = creer();
    spyOn(c.panneau, 'hide');
    c.lancer();
    reponse.error(new Error('500'));
    expect(c.exportEnCours).toBeFalse();
  });

  it('télécharge le fichier nommé avec la date du jour et l’extension du format', () => {
    const c = creer();
    spyOn(c.panneau, 'hide');
    const clics: string[] = [];
    spyOn(HTMLAnchorElement.prototype, 'click').and.callFake(function (this: HTMLAnchorElement) { clics.push(this.download); });
    c.format.setValue('excel');
    c.lancer();
    reponse.next(new Blob(['x']));
    expect(clics.length).toBe(1);
    expect(clics[0]).toMatch(/^essai_\d{4}-\d{2}-\d{2}\.xlsx$/);
    expect(c.exportEnCours).toBeFalse();
  });

  it('rouvre le panneau avec toutes les colonnes recochées (pas de mémorisation)', () => {
    const c = creer();
    c.cases.at(1).setValue(false);
    c.format.setValue('excel');
    spyOn(c.panneau, 'toggle');
    c.ouvrir(new MouseEvent('click'));
    expect(c.nombreCochees).toBe(3);
    expect(c.format.value).toBe('pdf');
  });

  it('avecColonnes répète le paramètre colonnes', () => {
    const p = avecColonnes(new HttpParams().set('numero', '12'), ['montant', 'statut']);
    expect(p.getAll('colonnes')).toEqual(['montant', 'statut']);
    expect(p.get('numero')).toBe('12');
  });
});
