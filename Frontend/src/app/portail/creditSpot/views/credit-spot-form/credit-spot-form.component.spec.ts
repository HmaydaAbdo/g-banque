import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { CreditSpotFormComponent } from './credit-spot-form.component';
import { testProviders } from '../../../../../testing/test-providers';

describe('CreditSpotFormComponent (GBAN-65)', () => {
  let fixture: ComponentFixture<CreditSpotFormComponent>;
  let component: CreditSpotFormComponent;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [CreditSpotFormComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(CreditSpotFormComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush({ content: [], page: { totalElements: 0 } }));
    http.verify();
  });

  it('le formulaire vide est invalide : banque, plafond, taux et dates sont obligatoires', () => {
    expect(component.form.invalid).toBeTrue();
    expect(Object.keys(component.form.controls).every(k => component.form.get(k)!.errors?.['required'])).toBeTrue();
  });

  it('le plafond doit être supérieur à zéro et le taux compris entre 0 et 100', () => {
    component.form.patchValue({ plafond: 0, tauxAnnuel: 101 });
    expect(component.f.plafond.errors?.['min']).toBeTruthy();
    expect(component.f.tauxAnnuel.errors?.['max']).toBeTruthy();

    component.form.patchValue({ plafond: 1000, tauxAnnuel: 5.5 });
    expect(component.f.plafond.valid).toBeTrue();
    expect(component.f.tauxAnnuel.valid).toBeTrue();
  });

  it('la date de fin ne peut pas précéder la date de début', () => {
    component.form.patchValue({ dateDebut: new Date(2027, 2, 1), dateFin: new Date(2026, 11, 1) });
    expect(component.form.errors?.['finAvantDebut']).toBeTrue();

    component.form.patchValue({ dateFin: new Date(2027, 5, 1) });
    expect(component.form.errors).toBeNull();
  });

  it('un formulaire complet est valide', () => {
    component.form.patchValue({
      banqueId: 1, plafond: 2000000, tauxAnnuel: 5.5, dateDebut: new Date(2026, 11, 1), dateFin: new Date(2027, 2, 1),
    });
    expect(component.form.valid).toBeTrue();
  });
});
