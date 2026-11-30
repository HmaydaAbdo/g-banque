import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { RemboursementListComponent } from './remboursement-list.component';
import { RemboursementCreditSpotResponseDto, StatutRemboursementCreditSpot } from '../../dtos/remboursement-credit-spot.dtos';
import { AuthService } from '../../../../auth/services/auth.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('RemboursementListComponent (GBAN-68)', () => {
  let fixture: ComponentFixture<RemboursementListComponent>;
  let component: RemboursementListComponent;
  let http: HttpTestingController;

  const remboursement = (id: number, statut: StatutRemboursementCreditSpot): RemboursementCreditSpotResponseDto => ({
    id, creditSpotId: 1, banqueId: 1, banqueNom: 'AWB', creditPlafond: 2000000, creditDateDebut: '2026-12-01', creditDateFin: '2027-03-01',
    libelle: 'Remboursement – Tirage chantier', observation: 'Premier tirage', montant: 250000, dateEmission: '2027-01-10',
    statut, dateOperation: statut === 'PAYE' ? '2027-01-11' : null, dateValeur: statut === 'PAYE' ? '2027-01-12' : null,
    agiosId: statut === 'PAYE' ? 7 : null, agiosTtc: statut === 'PAYE' ? 623.34 : null, agiosRapproche: statut === 'PAYE' ? false : null,
  });

  const page = (lignes: unknown[]) =>
    ({ content: lignes, page: { size: 10, number: 0, totalElements: lignes.length, totalPages: 1 } });

  const recherches = () => http.match(r => r.method === 'POST' && r.url.endsWith('remboursements-credit-spot/search'));

  const charger = (lignes: RemboursementCreditSpotResponseDto[]) => {
    recherches().forEach(req => req.flush(page(lignes)));
    http.match(r => !r.url.includes('remboursements-credit-spot')).forEach(req => req.flush(page([])));
    fixture.detectChanges();
  };

  const ouvrir = () => {
    TestBed.configureTestingModule({ imports: [RemboursementListComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(RemboursementListComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  };

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('ouvre sur tous les remboursements et propose « Ajouter un remboursement »', () => {
    ouvrir();
    const premiere = recherches();

    expect(premiere[0].request.body).toEqual(jasmine.objectContaining({ statut: undefined, banqueId: undefined }));
    premiere.forEach(req => req.flush(page([])));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Ajouter un remboursement');
    expect(component.hasActiveFilter).toBeFalse();
  });

  it('affiche toutes les colonnes (sans échéance), les montants et le statut en clair', () => {
    ouvrir();
    charger([remboursement(1, 'PREVU'), remboursement(2, 'PAYE')]);
    const texte: string = fixture.nativeElement.textContent;

    ['Banque', 'Crédit', 'Libellé', 'Montant (DH)', 'Agios TTC (DH)', 'Date d\'émission', 'Statut', 'Date d\'opération', 'Date de valeur',
      'Observation', 'Actions'].forEach(colonne => expect(texte).toContain(colonne));
    expect(texte).not.toContain('Date d\'échéance');
    expect(texte).toContain('Remboursement – Tirage chantier');
    expect(texte).toContain('250,000.00');
    expect(texte).toContain('10/01/2027');
    expect(texte).toContain('Prévu');
    expect(texte).toContain('Payé');
    expect(fixture.nativeElement.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('GBAN-70 : l\'agios TTC du remboursement payé s\'affiche (« calculé » tant qu\'il n\'est pas rapproché), « — » sinon', () => {
    ouvrir();
    charger([remboursement(1, 'PREVU'), remboursement(2, 'PAYE'), { ...remboursement(3, 'PAYE'), agiosTtc: 625, agiosRapproche: true }]);
    const lignes: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('tbody tr'));

    expect(lignes[0].textContent).toContain('—');
    expect(lignes[1].textContent).toContain('623.34');
    expect(lignes[1].textContent).toContain('calculé');
    expect(lignes[2].textContent).toContain('625.00');
    expect(lignes[2].textContent).not.toContain('calculé');
  });

  it('GBAN-87 : un remboursement prévu affiche son agios prévisionnel', () => {
    ouvrir();
    charger([{ ...remboursement(1, 'PREVU'), agiosId: 8, agiosTtc: 1100, agiosRapproche: false }]);
    const ligne: HTMLElement = fixture.nativeElement.querySelector('tbody tr');

    expect(ligne.textContent).toContain('1,100.00');
    expect(ligne.textContent).toContain('prévisionnel');
    expect(ligne.textContent).not.toContain('calculé');
  });

  it('un remboursement prévu se modifie ; payé, il se corrige depuis sa transaction', () => {
    ouvrir();
    charger([]);

    expect(component.peutModifier(remboursement(1, 'PREVU'))).toBeTrue();
    expect(component.peutModifier(remboursement(2, 'PAYE'))).toBeFalse();
  });

  it('suppression réservée à l\'administrateur système ; aucun retour manuel à « prévu » (GBAN-70)', () => {
    ouvrir();
    const auth = TestBed.inject(AuthService);
    const admin = spyOn(auth, 'isSystemAdmin').and.returnValue(false);
    charger([remboursement(1, 'PREVU'), remboursement(2, 'PAYE')]);

    expect(component.peutSupprimer(remboursement(1, 'PREVU'))).toBeFalse();
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(0);

    admin.and.returnValue(true);
    fixture.detectChanges();
    expect(component.peutSupprimer(remboursement(2, 'PAYE'))).toBeFalse();
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-trash').length).toBe(1);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-undo').length).toBe(0);
  });

  it('chaque filtre est transmis au serveur et « Réinitialiser » les efface', () => {
    ouvrir();
    charger([]);

    component.filterForm.patchValue({
      libelle: ' solde ', observation: 'tirage', statut: 'PREVU', montantMin: 100, montantMax: 900,
      dateEmission: [new Date(2027, 0, 1), new Date(2027, 0, 31)],
      dateOperation: [new Date(2027, 0, 11), null],
      dateValeur: [new Date(2027, 0, 12), new Date(2027, 0, 12)],
    });

    expect(component.criteres()).toEqual(jasmine.objectContaining({
      libelle: 'solde', observation: 'tirage', statut: 'PREVU', montantMin: 100, montantMax: 900,
      dateEmissionDebut: '2027-01-01', dateEmissionFin: '2027-01-31',
      dateOperationDebut: '2027-01-11', dateOperationFin: undefined,
      dateValeurDebut: '2027-01-12', dateValeurFin: '2027-01-12',
    }));
    expect(component.hasActiveFilter).toBeTrue();

    component.clearFilters();
    expect(component.hasActiveFilter).toBeFalse();
  });

  it('affiche « Aucun remboursement de crédit spot trouvé » quand la liste est vide', () => {
    ouvrir();
    charger([]);

    expect(fixture.nativeElement.textContent).toContain('Aucun remboursement de crédit spot trouvé');
  });
});
