import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { DeblocageListComponent } from './deblocage-list.component';
import { DeblocageCreditSpotResponseDto, StatutDeblocageCreditSpot } from '../../dtos/deblocage-credit-spot.dtos';
import { AuthService } from '../../../../auth/services/auth.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('DeblocageListComponent (GBAN-67)', () => {
  let fixture: ComponentFixture<DeblocageListComponent>;
  let component: DeblocageListComponent;
  let http: HttpTestingController;

  const deblocage = (id: number, statut: StatutDeblocageCreditSpot): DeblocageCreditSpotResponseDto => ({
    id, creditSpotId: 1, banqueId: 1, banqueNom: 'AWB', creditPlafond: 2000000, creditDateDebut: '2026-12-01', creditDateFin: '2027-03-01',
    libelle: 'Tirage chantier', observation: 'Premier tirage', montant: 250000, dateEmission: '2026-12-10', dateEcheance: '2027-01-10',
    statut, dateOperation: statut === 'PAYE' ? '2026-12-11' : null, dateValeur: statut === 'PAYE' ? '2026-12-12' : null,
  });

  const page = (lignes: unknown[]) =>
    ({ content: lignes, page: { size: 10, number: 0, totalElements: lignes.length, totalPages: 1 } });

  const recherches = () => http.match(r => r.method === 'POST' && r.url.endsWith('deblocages-credit-spot/search'));

  const charger = (lignes: DeblocageCreditSpotResponseDto[]) => {
    recherches().forEach(req => req.flush(page(lignes)));
    http.match(r => !r.url.includes('deblocages-credit-spot')).forEach(req => req.flush(page([])));
    fixture.detectChanges();
  };

  const ouvrir = () => {
    TestBed.configureTestingModule({ imports: [DeblocageListComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(DeblocageListComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  };

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('ouvre sur tous les déblocages et propose « Ajouter un déblocage »', () => {
    ouvrir();
    const premiere = recherches();

    expect(premiere[0].request.body).toEqual(jasmine.objectContaining({ statut: undefined, banqueId: undefined }));
    premiere.forEach(req => req.flush(page([])));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Ajouter un déblocage');
    expect(component.hasActiveFilter).toBeFalse();
  });

  it('affiche toutes les colonnes, les montants en français et le statut en clair', () => {
    ouvrir();
    charger([deblocage(1, 'PREVU'), deblocage(2, 'PAYE')]);
    const texte: string = fixture.nativeElement.textContent;

    ['Banque', 'Crédit', 'Libellé', 'Montant (DH)', 'Date d\'émission', 'Date d\'échéance', 'Statut', 'Date d\'opération',
      'Date de valeur', 'Observation', 'Actions'].forEach(colonne => expect(texte).toContain(colonne));
    expect(texte).toContain('AWB');
    expect(texte).toContain('250,000.00');
    expect(texte).toContain('10/12/2026');
    expect(texte).toContain('10/01/2027');
    expect(texte).toContain('Prévu');
    expect(texte).toContain('Payé');
    expect(fixture.nativeElement.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('un déblocage prévu se modifie ; un déblocage payé n\'a pas cette action', () => {
    ouvrir();
    charger([]);

    expect(component.peutModifier(deblocage(1, 'PREVU'))).toBeTrue();
    expect(component.peutModifier(deblocage(2, 'PAYE'))).toBeFalse();
  });

  it('suppression et retour à « prévu » : réservés à l\'administrateur système, selon le statut', () => {
    ouvrir();
    const auth = TestBed.inject(AuthService);
    const admin = spyOn(auth, 'isSystemAdmin').and.returnValue(false);
    charger([]);

    expect(component.peutSupprimer(deblocage(1, 'PREVU'))).toBeFalse();
    expect(component.peutRemettrePrevu(deblocage(2, 'PAYE'))).toBeFalse();

    admin.and.returnValue(true);
    expect(component.peutSupprimer(deblocage(1, 'PREVU'))).toBeTrue();
    expect(component.peutSupprimer(deblocage(2, 'PAYE'))).toBeFalse();
    expect(component.peutRemettrePrevu(deblocage(2, 'PAYE'))).toBeTrue();
    expect(component.peutRemettrePrevu(deblocage(1, 'PREVU'))).toBeFalse();
  });

  it('les icônes de suppression et de retour n\'apparaissent que pour l\'administrateur système', () => {
    ouvrir();
    const auth = TestBed.inject(AuthService);
    const admin = spyOn(auth, 'isSystemAdmin').and.returnValue(false);
    charger([deblocage(1, 'PREVU'), deblocage(2, 'PAYE')]);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(0);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-undo').length).toBe(0);

    admin.and.returnValue(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(1);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-undo').length).toBe(1);
  });

  it('chaque filtre est transmis au serveur (texte, montants, périodes) et « Réinitialiser » les efface', () => {
    ouvrir();
    charger([]);

    component.filterForm.patchValue({
      libelle: ' chantier ', observation: 'tirage', statut: 'PAYE', montantMin: 100, montantMax: 900,
      dateEmission: [new Date(2026, 11, 1), new Date(2026, 11, 31)],
      dateEcheance: [new Date(2027, 0, 1), null],
      dateOperation: [new Date(2026, 11, 11), new Date(2026, 11, 11)],
      dateValeur: [new Date(2026, 11, 12), new Date(2026, 11, 12)],
    });

    expect(component.criteres()).toEqual(jasmine.objectContaining({
      libelle: 'chantier', observation: 'tirage', statut: 'PAYE', montantMin: 100, montantMax: 900,
      dateEmissionDebut: '2026-12-01', dateEmissionFin: '2026-12-31',
      dateEcheanceDebut: '2027-01-01', dateEcheanceFin: undefined,
      dateOperationDebut: '2026-12-11', dateOperationFin: '2026-12-11',
      dateValeurDebut: '2026-12-12', dateValeurFin: '2026-12-12',
    }));
    expect(component.hasActiveFilter).toBeTrue();

    component.clearFilters();
    expect(component.hasActiveFilter).toBeFalse();
  });

  it('affiche « Aucun déblocage de crédit spot trouvé » quand la liste est vide', () => {
    ouvrir();
    charger([]);

    expect(fixture.nativeElement.textContent).toContain('Aucun déblocage de crédit spot trouvé');
  });
});
