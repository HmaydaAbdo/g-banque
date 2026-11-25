import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { RemboursementFormComponent } from './remboursement-form.component';
import { CreditSpotResponseDto } from '../../dtos/credit-spot.dtos';
import { testProviders } from '../../../../../testing/test-providers';

describe('RemboursementFormComponent (GBAN-68)', () => {
  let fixture: ComponentFixture<RemboursementFormComponent>;
  let component: RemboursementFormComponent;
  let http: HttpTestingController;

  const credit = (id: number): CreditSpotResponseDto => ({
    id, banqueId: 1, banqueNom: 'AWB', plafond: 2000000, tauxAnnuel: 5.5, dateDebut: '2026-12-01', dateFin: '2027-03-01', statut: 'ACTIF',
    encours: 0, disponible: 2000000,
  });

  const page = (lignes: CreditSpotResponseDto[], totalPages = 1) =>
    ({ content: lignes, page: { size: 20, number: 0, totalElements: lignes.length, totalPages } });

  const flushCredits = (lignes: CreditSpotResponseDto[]) =>
    http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search')).forEach(req => req.flush(page(lignes)));

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [RemboursementFormComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(RemboursementFormComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('le formulaire vide est invalide : crédit, libellé, observation, montant et date d\'émission sont obligatoires', () => {
    expect(component.form.invalid).toBeTrue();
    expect(Object.keys(component.form.controls)).toEqual(['creditSpotId', 'libelle', 'observation', 'montant', 'dateEmission']);
    expect(Object.keys(component.form.controls).every(k => component.form.get(k)!.errors?.['required'])).toBeTrue();
  });

  it('ne propose que les crédits actifs', () => {
    const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));
    expect(recherche.length).toBe(1);
    expect(recherche[0].request.body).toEqual({ statut: 'ACTIF' });
    recherche[0].flush(page([credit(1)]));
    expect(component.creditOptions[0].label).toContain('AWB');
  });

  it('le montant doit être supérieur à zéro', () => {
    flushCredits([]);
    component.form.patchValue({ montant: 0 });
    expect(component.f.montant.errors?.['min']).toBeTruthy();
  });

  it('un formulaire complet est valide et n\'envoie pas d\'échéance', () => {
    flushCredits([credit(1)]);
    component.form.patchValue({
      creditSpotId: 1, libelle: 'Solde', observation: 'Obs', montant: 250000, dateEmission: new Date(2027, 0, 10),
    });
    expect(component.form.valid).toBeTrue();
    expect(fixture.nativeElement.textContent).not.toContain('échéance');
  });
});
