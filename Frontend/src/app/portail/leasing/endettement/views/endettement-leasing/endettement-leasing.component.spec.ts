import { HttpTestingController } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { testProviders } from '../../../../../../testing/test-providers';
import { EndettementLeasing, LigneEndettement } from '../../dtos/endettement-leasing';
import { EndettementLeasingComponent } from './endettement-leasing.component';

describe('EndettementLeasingComponent (GBAN-101)', () => {
  let fixture: ComponentFixture<EndettementLeasingComponent>;
  let component: EndettementLeasingComponent;
  let http: HttpTestingController;
  const annee = new Date().getFullYear();

  const ligne = (libelle: string, prelevement: number, investissement: number, endettement: number | null): LigneEndettement =>
    ({ libelle, prelevement, investissement, endettement });

  const tableau: EndettementLeasing = {
    cumul: ligne('Cumul 2025', 1000000.63, 3000000.73, 2000000.1),
    mois: [ligne('Janvier 2026', 100000.86, 500000.13, 2399999.37), ligne('Février 2026', 0, 0, 2399999.37)],
    total: ligne('Total 2026', 100000.86, 500000.13, null),
  };

  const vide: EndettementLeasing = {
    cumul: ligne('Cumul 2025', 0, 0, 0), mois: [ligne('Janvier 2026', 0, 0, 0)], total: ligne('Total 2026', 0, 0, null),
  };

  const demande = () => http.expectOne(r => r.url.endsWith('endettement-leasing'));
  const choisir = (debut: number, fin: number) =>
    component.filterForm.patchValue({ debut: new Date(debut, 0, 1), fin: new Date(fin, 0, 1) });
  const texte = (): string => fixture.nativeElement.textContent;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [EndettementLeasingComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(EndettementLeasingComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('ouvre sur l\'année en cours, avec l\'indication de chargement', () => {
    const req = demande();
    expect(req.request.params.get('anneeDebut')).toBe(String(annee));
    expect(req.request.params.get('anneeFin')).toBe(String(annee));
    expect(texte()).toContain('Chargement en cours...');
    req.flush(tableau);
  });

  it('affiche le cumul en tête, les mois, puis le total sans endettement', () => {
    demande().flush(tableau);
    fixture.detectChanges();

    const lignes: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('tbody tr'));
    expect(lignes.map(l => l.querySelector('td')!.textContent)).toEqual(['Cumul 2025', 'Janvier 2026', 'Février 2026']);
    expect(lignes[0].textContent).toContain('2,000,000.10');
    expect(lignes[1].textContent).toContain('2,399,999.37');
    const total: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('tfoot td'));
    expect(total.map(c => c.textContent)).toEqual(['Total 2026', '100,000.86', '500,000.13', '']);
  });

  it('affiche « Aucun leasing sur cette période » quand tous les montants sont nuls', () => {
    demande().flush(vide);
    fixture.detectChanges();

    expect(texte()).toContain('Aucun leasing sur cette période.');
    expect(fixture.nativeElement.querySelector('tfoot tr')).toBeNull();
  });

  it('une erreur ne se confond pas avec un tableau vide et peut être réessayée', () => {
    demande().flush({}, { status: 500, statusText: 'Erreur' });
    fixture.detectChanges();
    expect(texte()).toContain('Le tableau n\'a pas pu être chargé.');
    expect(texte()).not.toContain('Aucun leasing');

    component.charger();
    demande().flush(tableau);
    fixture.detectChanges();
    expect(texte()).toContain('Janvier 2026');
  });

  it('une plage d\'années est transmise, et une plage inversée se recale sur l\'année choisie', () => {
    demande().flush(tableau);

    choisir(2024, 2026);
    component.changerFin();
    let req = demande();
    expect(req.request.params.get('anneeDebut')).toBe('2024');
    expect(req.request.params.get('anneeFin')).toBe('2026');
    req.flush(tableau);

    choisir(2027, 2026);
    component.changerDebut();
    req = demande();
    expect(req.request.params.get('anneeFin')).toBe('2027');
    req.flush(tableau);

    choisir(2027, 2023);
    component.changerFin();
    req = demande();
    expect(req.request.params.get('anneeDebut')).toBe('2023');
    req.flush(tableau);
  });

  it('un changement rapide de période annule la demande précédente', () => {
    const premiere = demande();
    choisir(2025, 2025);
    component.changerDebut();

    expect(premiere.cancelled).toBeTrue();
    demande().flush(tableau);
  });

  it('l\'export reprend la période affichée et les colonnes choisies', () => {
    demande().flush(tableau);
    choisir(2025, 2026);

    component.exporter('excel', ['prelevement', 'endettement']).subscribe();
    const req = http.expectOne(r => r.url.endsWith('endettement-leasing/export/excel'));
    expect(req.request.params.get('anneeDebut')).toBe('2025');
    expect(req.request.params.get('anneeFin')).toBe('2026');
    expect(req.request.params.getAll('colonnes')).toEqual(['prelevement', 'endettement']);
    req.flush(new Blob());
  });

  it('« Réinitialiser » n\'apparaît que hors de l\'année en cours et y ramène', () => {
    demande().flush(tableau);
    expect(component.hasActiveFilter).toBeFalse();

    choisir(annee - 1, annee);
    expect(component.hasActiveFilter).toBeTrue();

    component.clearFilters();
    const req = demande();
    expect(req.request.params.get('anneeDebut')).toBe(String(annee));
    req.flush(tableau);
    expect(component.hasActiveFilter).toBeFalse();
  });
});
