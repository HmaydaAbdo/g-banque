import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { CreditSpotListComponent } from './credit-spot-list.component';
import { CreditSpotResponseDto, StatutCreditSpot } from '../../dtos/credit-spot.dtos';
import { AuthService } from '../../../../auth/services/auth.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('CreditSpotListComponent (GBAN-65)', () => {
  let fixture: ComponentFixture<CreditSpotListComponent>;
  let component: CreditSpotListComponent;
  let http: HttpTestingController;

  const credit = (id: number, statut: StatutCreditSpot): CreditSpotResponseDto => ({
    id, banqueId: 1, banqueNom: 'AWB', plafond: 2000000, tauxAnnuel: 5.5, dateDebut: '2026-12-01', dateFin: '2027-03-01', statut,
  });

  const page = (lignes: unknown[]) =>
    ({ content: lignes, page: { size: 10, number: 0, totalElements: lignes.length, totalPages: 1 } });

  const charger = (lignes: CreditSpotResponseDto[]) => {
    http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search')).forEach(req => req.flush(page(lignes)));
    http.match(r => !r.url.includes('credits-spot')).forEach(req => req.flush(page([])));
    fixture.detectChanges();
  };

  const ouvrir = () => {
    TestBed.configureTestingModule({ imports: [CreditSpotListComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(CreditSpotListComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  };

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('ouvre par défaut sur les crédits actifs et propose « Ajouter un crédit »', () => {
    ouvrir();
    const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));

    expect(component.filterForm.value.statut).toBe('ACTIF');
    expect(recherche[0].request.body).toEqual({ banqueId: undefined, statut: 'ACTIF' });
    recherche.forEach(req => req.flush(page([])));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Ajouter un crédit');
  });

  it('le filtre Archivé demande les crédits archivés', () => {
    ouvrir();
    charger([]);
    component.filterForm.patchValue({ statut: 'ARCHIVE' });

    component.applyFilters();
    return new Promise<void>(fini => setTimeout(() => {
      const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));
      expect(recherche[recherche.length - 1].request.body).toEqual({ banqueId: undefined, statut: 'ARCHIVE' });
      recherche.forEach(req => req.flush(page([])));
      fini();
    }, 10));
  });

  it('un crédit actif se modifie et s\'archive ; un crédit archivé n\'a aucune de ces actions', () => {
    ouvrir();
    charger([]);

    expect(component.peutModifier(credit(1, 'ACTIF'))).toBeTrue();
    expect(component.peutArchiver(credit(1, 'ACTIF'))).toBeTrue();
    expect(component.peutModifier(credit(2, 'ARCHIVE'))).toBeFalse();
    expect(component.peutArchiver(credit(2, 'ARCHIVE'))).toBeFalse();
  });

  it('affiche les colonnes et les montants au format français, avec le statut en clair', () => {
    ouvrir();
    charger([credit(1, 'ACTIF'), credit(2, 'ARCHIVE')]);
    const texte: string = fixture.nativeElement.textContent;

    expect(texte).toContain('AWB');
    expect(texte).toContain('2,000,000.00');
    expect(texte).toContain('01/12/2026');
    expect(texte).toContain('Actif');
    expect(texte).toContain('Archivé');
    expect(fixture.nativeElement.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('affiche « Aucun crédit spot trouvé » quand la liste est vide', () => {
    ouvrir();
    charger([]);

    expect(fixture.nativeElement.textContent).toContain('Aucun crédit spot trouvé');
  });

  it('la suppression n\'est visible que pour l\'administrateur système', () => {
    ouvrir();
    const auth = TestBed.inject(AuthService);
    spyOn(auth, 'isSystemAdmin').and.returnValue(false);
    charger([credit(1, 'ACTIF')]);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(0);

    (auth.isSystemAdmin as jasmine.Spy).and.returnValue(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(1);
  });

  it('« Réinitialiser » n’apparaît que si un filtre s’écarte de l’affichage par défaut (crédits actifs)', () => {
    ouvrir();
    charger([]);

    expect(component.hasActiveFilter).toBeFalse();
    component.filterForm.patchValue({ banque: { id: 1, nom: 'AWB' } as never });
    expect(component.hasActiveFilter).toBeTrue();
    component.clearFilters();
    expect(component.hasActiveFilter).toBeFalse();
    expect(component.filterForm.value.statut).toBe('ACTIF');

    component.filterForm.patchValue({ statut: 'ARCHIVE' });
    expect(component.hasActiveFilter).toBeTrue();
  });
});
