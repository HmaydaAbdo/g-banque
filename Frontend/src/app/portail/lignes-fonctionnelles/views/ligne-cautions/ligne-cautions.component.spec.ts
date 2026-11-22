import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, provideRouter, Router } from '@angular/router';

import { LigneCautionsComponent } from './ligne-cautions.component';
import { LigneCautionsResponse } from '../../dtos/LigneCautionsResponse';
import { LineNavigationService, LineType } from '../../services/LineNavigationService';
import { testProviders } from '../../../../../testing/test-providers';

const detail = (marcheNumero: string | null = null): LigneCautionsResponse => ({
  dateReference: '2026-11-10', banqueNom: 'AWB', natureLabel: 'Cautions Définitives', marcheNumero,
  plafond: 10000, encours: 300, solde: 9700,
  cautions: [
    { id: 1, numeroCaution: 'C-1', marcheNumero: 'M1', designation: 'Une', montant: 100, dateDePrise: '2026-09-01', dateDeMainLevee: null },
    { id: 2, numeroCaution: 'C-2', marcheNumero: 'M1', designation: null, montant: 200, dateDePrise: '2026-09-10', dateDeMainLevee: '2026-12-01' },
  ],
});

function monter(type: string, dateReference: string | null) {
  TestBed.configureTestingModule({
    imports: [LigneCautionsComponent],
    providers: [
      ...testProviders,
      provideRouter([]),
      {
        provide: ActivatedRoute,
        useValue: {
          snapshot: {
            paramMap: { get: () => '7' },
            queryParamMap: { get: (k: string) => (k === 'type' ? type : dateReference) },
          },
        },
      },
    ],
  });
  const fixture: ComponentFixture<LigneCautionsComponent> = TestBed.createComponent(LigneCautionsComponent);
  const http = TestBed.inject(HttpTestingController);
  fixture.detectChanges();
  return { fixture, http };
}

describe('LigneCautionsComponent', () => {

  it("ligne générale : charge les cautions à la date reprise de la liste et affiche l'encours", () => {
    const { fixture, http } = monter('general', '2026-11-10');

    const req = http.expectOne(r => r.url.endsWith('/lignes-fonctionnelles/7/cautions'));
    expect(req.request.params.get('dateReference')).toBe('2026-11-10');
    req.flush(detail());
    fixture.detectChanges();

    const texte = fixture.nativeElement.textContent as string;
    expect(texte).toContain('C-1');
    expect(texte).toContain('C-2');
    expect(texte).toContain('Total = encours');
    expect(texte).toContain('300.00');
    expect(texte).toContain('AWB');
    http.verify();
  });

  it('ligne spécifique sans date : appelle la route spécifique sans paramètre et affiche le marché', () => {
    const { fixture, http } = monter('specific', null);

    const req = http.expectOne(r => r.url.endsWith('/lignes-fonctionnelles-specifiques/7/cautions'));
    expect(req.request.params.has('dateReference')).toBeFalse();
    req.flush(detail('M1-77'));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('M1-77');
    http.verify();
  });

  it('aucune caution : le tableau le dit', () => {
    const { fixture, http } = monter('general', null);

    http.expectOne(r => r.url.endsWith('/lignes-fonctionnelles/7/cautions')).flush({ ...detail(), cautions: [], encours: 0, solde: 10000 });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Aucune caution ne consomme cette ligne');
    http.verify();
  });
});

describe('LineNavigationService — lignes de caution', () => {
  it("ouvre le détail des cautions avec le type de ligne et la date, au lieu de l'avertissement", () => {
    TestBed.configureTestingModule({ providers: [...testProviders, provideRouter([])] });
    const router = TestBed.inject(Router);
    const navigate = spyOn(router, 'navigate').and.resolveTo(true);

    TestBed.inject(LineNavigationService).redirectToLineDetails(9, 'Cautions Définitives', LineType.SPECIFIC,
      { natureCaution: true, dateReference: '2026-11-10' });

    expect(navigate).toHaveBeenCalledWith(['/portail', 'cautions-ligne', 9],
      { queryParams: { type: 'specific', dateReference: '2026-11-10' } });
  });
});
