import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';

import { CreditSpotListComponent } from './credit-spot-list.component';
import { CreditSpotResponseDto, StatutCreditSpot } from '../../dtos/credit-spot.dtos';
import { AuthService } from '../../../../auth/services/auth.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('CreditSpotListComponent (GBAN-65, GBAN-71)', () => {
  let fixture: ComponentFixture<CreditSpotListComponent>;
  let component: CreditSpotListComponent;
  let http: HttpTestingController;

  const credit = (id: number, statut: StatutCreditSpot, encours = 500000): CreditSpotResponseDto => ({
    id, banqueId: 1, banqueNom: 'AWB', plafond: 2000000, tauxAnnuel: 5.5, dateDebut: '2026-12-01', dateFin: '2027-03-01', statut,
    encours, disponible: 2000000 - encours,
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

  /** Relance la recherche (applyFilters passe par un setTimeout) et rend la dernière requête. */
  const rechercheApresFiltre = () => new Promise<ReturnType<HttpTestingController['match']>[number]>(fini => {
    component.applyFilters();
    setTimeout(() => {
      const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));
      const derniere = recherche[recherche.length - 1];
      recherche.forEach(req => req.flush(page([])));
      fini(derniere);
    }, 10);
  });

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('ouvre par défaut sur les crédits actifs, encours prévisionnel à aujourd\'hui, et propose « Ajouter un crédit »', () => {
    ouvrir();
    const recherche = http.match(r => r.method === 'POST' && r.url.endsWith('credits-spot/search'));

    expect(component.filterForm.value.statut).toBe('ACTIF');
    expect(recherche[0].request.body).toEqual({ banqueId: undefined, statut: 'ACTIF' });
    expect(recherche[0].request.params.get('payeSeulement')).toBe('false');
    expect(recherche[0].request.params.has('dateReference')).toBeFalse();
    recherche.forEach(req => req.flush(page([])));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Ajouter un crédit');
    expect(fixture.nativeElement.textContent).toContain('Prévisionnel (Payé + Prévu)');
  });

  it('le filtre Archivé demande les crédits archivés', async () => {
    ouvrir();
    charger([]);
    component.filterForm.patchValue({ statut: 'ARCHIVE' });

    const req = await rechercheApresFiltre();
    expect(req.request.body).toEqual({ banqueId: undefined, statut: 'ARCHIVE' });
  });

  it('« Encours au » et « Payé uniquement » sont transmis à la recherche', async () => {
    ouvrir();
    charger([]);
    component.filterForm.patchValue({ dateReference: new Date(2026, 3, 15), payeSeulement: true });

    const req = await rechercheApresFiltre();
    expect(req.request.params.get('dateReference')).toBe('2026-04-15');
    expect(req.request.params.get('payeSeulement')).toBe('true');
  });

  it('l\'export reprend la date et la vue de l\'encours', () => {
    ouvrir();
    charger([]);
    component.filterForm.patchValue({ dateReference: new Date(2026, 3, 15), payeSeulement: true });

    component.exporter('pdf', ['banque', 'statut']).subscribe();
    const req = http.expectOne(r => r.url.endsWith('credits-spot/export/pdf'));
    expect(req.request.params.get('dateReference')).toBe('2026-04-15');
    expect(req.request.params.get('payeSeulement')).toBe('true');
    expect(req.request.params.get('statut')).toBe('ACTIF');
    expect(req.request.params.getAll('colonnes')).toEqual(['banque', 'statut']);
    req.flush(new Blob());
  });

  it('un crédit actif se modifie et s\'archive ; un crédit archivé n\'a aucune de ces actions', () => {
    ouvrir();
    charger([]);

    expect(component.peutModifier(credit(1, 'ACTIF'))).toBeTrue();
    expect(component.peutArchiver(credit(1, 'ACTIF'))).toBeTrue();
    expect(component.peutModifier(credit(2, 'ARCHIVE'))).toBeFalse();
    expect(component.peutArchiver(credit(2, 'ARCHIVE'))).toBeFalse();
  });

  it('affiche les colonnes, dont l\'encours et le disponible, au format français avec le statut en clair', () => {
    ouvrir();
    charger([credit(1, 'ACTIF'), credit(2, 'ARCHIVE')]);
    const texte: string = fixture.nativeElement.textContent;

    expect(texte).toContain('AWB');
    expect(texte).toContain('2,000,000.00');
    expect(texte).toContain('500,000.00');
    expect(texte).toContain('1,500,000.00');
    expect(texte).toContain('Encours (DH)');
    expect(texte).toContain('Disponible (DH)');
    expect(texte).toContain('01/12/2026');
    expect(texte).toContain('Actif');
    expect(texte).toContain('Archivé');
    expect(fixture.nativeElement.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('un disponible négatif (plafond dépassé) est signalé', () => {
    ouvrir();
    charger([credit(1, 'ACTIF', 2100000)]);

    const signales = fixture.nativeElement.querySelectorAll('td.credit-depassement');
    expect(signales.length).toBe(1);
    expect(signales[0].textContent).toContain('-100,000.00');
  });

  it('le détail de l\'encours s\'ouvre avec la date et la vue de la liste', () => {
    ouvrir();
    charger([]);
    const router = TestBed.inject(Router);
    const nav = spyOn(router, 'navigate').and.resolveTo(true);

    component.voirEncours(credit(7, 'ACTIF'));
    expect(nav).toHaveBeenCalledWith(['/portail/credits-spot/encours', 7],
      { queryParams: { dateReference: undefined, payeSeulement: undefined } });

    component.filterForm.patchValue({ dateReference: new Date(2026, 3, 15), payeSeulement: true });
    component.voirEncours(credit(7, 'ACTIF'));
    expect(nav).toHaveBeenCalledWith(['/portail/credits-spot/encours', 7],
      { queryParams: { dateReference: '2026-04-15', payeSeulement: true } });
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

  it('« Réinitialiser » n’apparaît que si un filtre s’écarte de l’affichage par défaut et y ramène tout', () => {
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
    component.clearFilters();

    component.filterForm.patchValue({ dateReference: new Date(2026, 3, 15) });
    expect(component.hasActiveFilter).toBeTrue();
    component.clearFilters();

    component.filterForm.patchValue({ payeSeulement: true });
    expect(component.hasActiveFilter).toBeTrue();
    component.clearFilters();
    expect(component.filterForm.value.payeSeulement).toBeFalse();
    expect(component.filterForm.value.dateReference).toBeNull();
  });
});
