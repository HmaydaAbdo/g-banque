import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { ConfirmationService } from 'primeng/api';

import { AgiosFormComponent } from './agios.form.component';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { testProviders } from '../../../../../testing/test-providers';

describe('AgiosFormComponent — création = ajout d\'un complément (GBAN-25)', () => {
  let fixture: ComponentFixture<AgiosFormComponent>;
  let component: AgiosFormComponent;
  let http: HttpTestingController;

  const agios = (id: number, surcharge: Partial<AgiosResponseDto> = {}): AgiosResponseDto => ({
    id, libelle: `Agios ${id}`, observation: 'obs', banqueId: 1, banqueNom: 'AWB', marcheId: null, marcheNumero: null, groupe: false, agiosGroupeId: null, dateEmission: '2026-09-30',
    status: 'PAYE', typeAgios: 'FACILITE_CAISSE', periodicite: 'TRIMESTRIEL', periodeNumero: 3, annee: 2026,
    montantFacture: 1000, montantCalcule: 900, agiosPrincipalId: null, individuel: false,
    ...surcharge,
  } as AgiosResponseDto);

  const page = (lignes: AgiosResponseDto[]) =>
    ({ content: lignes, page: { size: 50, number: 0, totalElements: lignes.length, totalPages: 1 } });

  const creer = (queryParams: Record<string, string> = {}) => {
    TestBed.configureTestingModule({
      imports: [AgiosFormComponent],
      providers: [...testProviders, {
        provide: ActivatedRoute,
        useValue: { paramMap: { subscribe: (f: (p: unknown) => void) => f(convertToParamMap({})) }, snapshot: { queryParamMap: convertToParamMap(queryParams) } },
      }],
    });
    fixture = TestBed.createComponent(AgiosFormComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  };

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('ne propose que les agios calculés payés, jamais un prévu, un complément ou une saisie manuelle', () => {
    creer();
    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/search'));
    expect(req.request.body.status).toBe('PAYE');
    req.flush(page([
      agios(1),
      agios(2, { status: 'PREVU' } as never),
      agios(3, { agiosPrincipalId: 1 }),
      agios(4, { typeAgios: null, montantCalcule: null }),
    ]));

    expect(component.principauxOptions.map(a => a.id)).toEqual([1]);
  });

  it('exige l\'agios principal, mais plus la banque, qui ne sert qu\'à filtrer', () => {
    creer();
    http.expectOne(r => r.url.endsWith('agios/search')).flush(page([agios(1)]));

    expect(component.agiosForm.controls.principalId.hasError('required')).toBeTrue();
    expect(component.agiosForm.controls.banqueId.valid).toBeTrue();
  });

  it('choisir le principal préremplit le libellé du complément', () => {
    creer();
    http.expectOne(r => r.url.endsWith('agios/search')).flush(page([agios(1)]));

    component.choisirPrincipal(1);

    expect(component.agiosForm.value.libelle).toBe('Complément – Agios 1');
    expect(component.agiosForm.value.principalId).toBe(1);
    expect(component.agiosForm.value.dateEmission).toEqual(jasmine.any(Date));
  });

  it('arrive avec le principal déjà choisi quand on vient de la ligne de l\'agios', () => {
    creer({ principalId: '1' });
    http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/1')).flush(agios(1));

    expect(component.agiosForm.value.principalId).toBe(1);
    expect(component.agiosForm.value.banqueId).toBe(1);
    expect(component.agiosForm.value.libelle).toBe('Complément – Agios 1');
  });

  it('refuse un principal inéligible venu de l\'adresse', () => {
    creer({ principalId: '4' });
    http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/4')).flush(agios(4, { status: 'PREVU' } as never));

    expect(component.agiosForm.value.principalId).toBeNull();
  });

  it('enregistre le complément sur le principal choisi, sans jamais créer d\'agios principal', () => {
    creer();
    http.expectOne(r => r.url.endsWith('agios/search')).flush(page([agios(1)]));
    const confirmation = fixture.debugElement.injector.get(ConfirmationService);
    spyOn(confirmation, 'confirm').and.callFake(c => { c.accept?.(); return confirmation; });
    component.choisirPrincipal(1);
    component.agiosForm.patchValue({ montantFacture: 250.5, observation: 'Revérification', dateEmission: new Date(2026, 10, 20) });

    component.onSubmit();

    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/1/complements'));
    expect(req.request.body).toEqual({
      libelle: 'Complément – Agios 1', observation: 'Revérification', montantFacture: 250.5, dateEmission: '2026-11-20',
    });
    http.expectNone(r => r.method === 'POST' && r.url.endsWith('/agios'));
    req.flush(agios(9));
  });
});
