import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { DeblocageFormComponent } from './deblocage-form.component';
import { CreditSpotResponseDto } from '../../dtos/credit-spot.dtos';
import { testProviders } from '../../../../../testing/test-providers';

describe('DeblocageFormComponent (GBAN-67)', () => {
  let fixture: ComponentFixture<DeblocageFormComponent>;
  let component: DeblocageFormComponent;
  let http: HttpTestingController;

  const credit = (id: number): CreditSpotResponseDto => ({
    id, banqueId: 1, banqueNom: 'AWB', plafond: 2000000, tauxAnnuel: 5.5, dateDebut: '2026-12-01', dateFin: '2027-03-01', statut: 'ACTIF',
    encours: 0, disponible: 2000000,
  });

  const page = (lignes: CreditSpotResponseDto[], totalPages = 1) =>
    ({ content: lignes, page: { size: 20, number: 0, totalElements: lignes.length, totalPages } });

  const flushCredits = (lignes: CreditSpotResponseDto[], totalPages = 1) =>
    http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search')).forEach(req => req.flush(page(lignes, totalPages)));

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [DeblocageFormComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(DeblocageFormComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('le formulaire vide est invalide : crédit, libellé, observation, montant et dates sont obligatoires', () => {
    expect(component.form.invalid).toBeTrue();
    expect(Object.keys(component.form.controls).every(k => component.form.get(k)!.errors?.['required'])).toBeTrue();
  });

  it('ne propose que les crédits actifs, page par page', () => {
    const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));
    expect(recherche.length).toBe(1);
    expect(recherche[0].request.body).toEqual({ statut: 'ACTIF' });
    expect(recherche[0].request.params.get('page')).toBe('0');
    recherche[0].flush(page([credit(2), credit(1)], 2));

    expect(component.creditOptions.map(o => o.id)).toEqual([2, 1]);
    component.chargerCredits();
    const suite = http.expectOne(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));
    expect(suite.request.params.get('page')).toBe('1');
    suite.flush(page([credit(0)], 2));
    expect(component.creditOptions.map(o => o.id)).toEqual([2, 1, 0]);

    component.chargerCredits();
    http.expectNone(r => r.url.endsWith('credits-spot/search'));
  });

  it('une option se lit « banque — plafond — période »', () => {
    flushCredits([credit(1)]);
    expect(component.creditOptions[0].label).toContain('AWB');
    expect(component.creditOptions[0].label).toContain('01/12/2026');
    expect(component.creditOptions[0].label).toContain('01/03/2027');
  });

  it('le montant doit être supérieur à zéro', () => {
    flushCredits([]);
    component.form.patchValue({ montant: 0 });
    expect(component.f.montant.errors?.['min']).toBeTruthy();
    component.form.patchValue({ montant: 100 });
    expect(component.f.montant.valid).toBeTrue();
  });

  it('l\'échéance doit suivre l\'émission', () => {
    flushCredits([]);
    component.form.patchValue({ dateEmission: new Date(2026, 11, 10), dateEcheance: new Date(2026, 11, 10) });
    expect(component.form.errors?.['echeanceAvantEmission']).toBeTrue();
    component.form.patchValue({ dateEcheance: new Date(2027, 0, 10) });
    expect(component.form.errors).toBeNull();
  });

  it('le crédit choisi borne la date d\'émission à sa période, et l\'échéance au lendemain de l\'émission', () => {
    flushCredits([credit(1)]);
    component.form.patchValue({ creditSpotId: 1, dateEmission: new Date(2026, 11, 10) });

    expect(component.emissionMin).toEqual(new Date(2026, 11, 1));
    expect(component.emissionMax).toEqual(new Date(2027, 2, 1));
    expect(component.echeanceMin).toEqual(new Date(2026, 11, 11));
  });

  it('changer de crédit écarte la date d\'émission qui sort de la période du nouveau crédit', () => {
    const autre = { ...credit(2), dateDebut: '2027-06-01', dateFin: '2027-09-01' };
    flushCredits([credit(1), autre]);
    component.form.patchValue({ creditSpotId: 1, dateEmission: new Date(2026, 11, 10) });

    component.form.patchValue({ creditSpotId: 2 });
    component.surChangementCredit();

    expect(component.f.dateEmission.value).toBeNull();
  });

  it('un formulaire complet est valide', () => {
    flushCredits([credit(1)]);
    component.form.patchValue({
      creditSpotId: 1, libelle: 'Tirage', observation: 'Obs', montant: 250000,
      dateEmission: new Date(2026, 11, 10), dateEcheance: new Date(2027, 0, 10),
    });
    expect(component.form.valid).toBeTrue();
  });
});
