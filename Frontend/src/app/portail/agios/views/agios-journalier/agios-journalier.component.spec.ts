import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';

import { AgiosJournalierComponent } from './agios-journalier.component';
import { testProviders } from '../../../../../testing/test-providers';

describe('AgiosJournalierComponent', () => {
  let fixture: ComponentFixture<AgiosJournalierComponent>;
  let http: HttpTestingController;

  const jour = (date: string, ttc: number, marche?: string) => ({
    id: 1, typeAgios: 'FACILITE_CAISSE', dateValeur: date, banqueId: 1, banqueNom: 'AWB',
    soldeJournalier: -1000, baseCalcul: 1000, tauxApplique: 9.5, agiosHT: 0.26, tva: 0.03, agiosTTC: ttc,
    dateCalcul: '2026-10-05T10:00:00Z', nbRecalculs: 0, marcheNumero: marche,
  });

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AgiosJournalierComponent],
      providers: [
        ...testProviders,
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '7' } } } },
      ],
    });
    fixture = TestBed.createComponent(AgiosJournalierComponent);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it("charge l'agios et ses jours depuis l'identifiant de la route et totalise les montants", () => {
    http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/7')).flush({
      id: 7, libelle: 'Agios T4 2026', banqueNom: 'AWB', typeAgios: 'FACILITE_CAISSE', periodicite: 'TRIMESTRIEL',
      periodeNumero: 4, annee: 2026, status: 'PREVU', montantCalcule: 0.58, montantFacture: null,
    });
    http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/7/journalier'))
      .flush([jour('2026-10-01', 0.29), jour('2026-10-02', 0.29)]);
    fixture.detectChanges();

    const c = fixture.componentInstance;
    expect(c.typeLabel).toBe('Facilité de Caisse');
    expect(c.periodeLabel).toBe('T4 2026');
    expect(c.jours.length).toBe(2);
    expect(c.totalTTC).toBeCloseTo(0.58, 2);
    expect(c.avecMarche).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('AWB');
  });

  it('affiche la colonne marché dès qu un jour est rattaché à un marché', () => {
    http.expectOne(r => r.url.endsWith('agios/7')).flush({ id: 7, typeAgios: 'PREFINANCEMENT', periodicite: 'TRIMESTRIEL', periodeNumero: 4, annee: 2026 });
    http.expectOne(r => r.url.endsWith('agios/7/journalier')).flush([jour('2026-10-01', 0.29, 'M-12')]);
    expect(fixture.componentInstance.avecMarche).toBeTrue();
  });

  it("n'affiche aucune ligne et des totaux nuls quand la liste est vide", () => {
    http.expectOne(r => r.url.endsWith('agios/7')).flush({ id: 7, typeAgios: 'FACILITE_CAISSE' });
    http.expectOne(r => r.url.endsWith('agios/7/journalier')).flush([]);
    expect(fixture.componentInstance.jours).toEqual([]);
    expect(fixture.componentInstance.loading).toBeFalse();
    expect(fixture.componentInstance.totalTTC).toBe(0);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Aucun détail journalier pour cet agios.');
  });

  it("charge la fiche de calcul (et non les jours) pour un agios sur LCN", () => {
    http.expectOne(r => r.url.endsWith('agios/7')).flush({
      id: 7, typeAgios: 'ESCOMPTE_LCN', periodicite: 'PAR_LCN', annee: 2026, status: 'PREVU',
    });
    http.expectOne(r => r.url.endsWith('agios/7/fiche-calcul')).flush({
      periodicite: 'PAR_LCN', origine: 'LCN n° 12', debut: '2026-10-01', fin: '2026-10-31', jours: 31, base: 100000,
      tauxAnnuel: 6, tauxTva: 10, interetsHt: 516.67, tva: 51.67, totalTtc: 568.34,
    });
    fixture.detectChanges();

    expect(fixture.componentInstance.fiche?.jours).toBe(31);
    expect(fixture.componentInstance.periodeLabel).toBe('2026');
    const texte = fixture.nativeElement.textContent;
    expect(texte).toContain('Fiche de calcul');
    expect(texte).toContain('01/10/2026');
    expect(texte).toContain('31/10/2026');
    expect(texte).toContain('36 000');
  });
});
