import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';

import { CreditSpotEncoursComponent } from './credit-spot-encours.component';
import { CreditSpotEncoursResponseDto } from '../../dtos/credit-spot.dtos';
import { testProviders } from '../../../../../testing/test-providers';

describe('CreditSpotEncoursComponent (GBAN-71)', () => {
  let fixture: ComponentFixture<CreditSpotEncoursComponent>;
  let component: CreditSpotEncoursComponent;
  let http: HttpTestingController;

  const detail = (encours: number, mouvements = true): CreditSpotEncoursResponseDto => ({
    credit: {
      id: 7, banqueId: 1, banqueNom: 'AWB', plafond: 1000000, tauxAnnuel: 5.5, dateDebut: '2026-01-01', dateFin: '2026-12-31',
      statut: 'ACTIF', encours, disponible: 1000000 - encours,
    },
    dateReference: '2026-04-15',
    payeSeulement: false,
    mouvements: mouvements ? [
      { nature: 'DEBLOCAGE', id: 1, libelle: 'Déblocage n°1', montant: 300000, statut: 'PAYE',
        dateEmission: '2026-03-01', dateValeur: '2026-03-05', dateComptee: '2026-03-05' },
      { nature: 'REMBOURSEMENT', id: 2, libelle: 'Remboursement n°1', montant: 100000, statut: 'PREVU',
        dateEmission: '2026-04-01', dateValeur: null, dateComptee: '2026-04-01' },
    ] : [],
  });

  const ouvrir = (query: Record<string, string> = {}) => {
    TestBed.configureTestingModule({
      imports: [CreditSpotEncoursComponent],
      providers: [
        ...testProviders,
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }), queryParamMap: convertToParamMap(query) } } },
      ],
    });
    fixture = TestBed.createComponent(CreditSpotEncoursComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  };

  const demande = () => http.expectOne(r => r.url.endsWith('credits-spot/7/encours'));

  afterEach(() => http.verify());

  it('sans paramètre : encours prévisionnel à aujourd\'hui', () => {
    ouvrir();
    const req = demande();
    expect(req.request.params.has('dateReference')).toBeFalse();
    expect(req.request.params.get('payeSeulement')).toBe('false');
    req.flush(detail(200000));
  });

  it('reprend la date et la vue venues de la liste', () => {
    ouvrir({ dateReference: '2026-04-15', payeSeulement: 'true' });
    const req = demande();
    expect(req.request.params.get('dateReference')).toBe('2026-04-15');
    expect(req.request.params.get('payeSeulement')).toBe('true');
    expect(component.payeSeulement).toBeTrue();
    req.flush(detail(300000));
  });

  it('affiche le crédit, les opérations signées et un total égal à l\'encours', () => {
    ouvrir();
    demande().flush(detail(200000));
    fixture.detectChanges();
    const texte: string = fixture.nativeElement.textContent;

    expect(texte).toContain('AWB');
    expect(texte).toContain('1,000,000.00 DH');
    expect(texte).toContain('Déblocage');
    expect(texte).toContain('Remboursement');
    expect(texte).toContain('+300,000.00');
    expect(texte).toContain('-100,000.00');
    expect(texte).toContain('Payé');
    expect(texte).toContain('Prévu');
    expect(texte).toContain('Total = encours');
    expect(texte).toContain('200,000.00');
  });

  it('un disponible négatif est signalé', () => {
    ouvrir();
    demande().flush(detail(1200000));
    fixture.detectChanges();
    const signale = fixture.nativeElement.querySelector('.encours-depassement');
    expect(signale?.textContent).toContain('-200,000.00');
  });

  it('état vide : aucun mouvement compté', () => {
    ouvrir();
    demande().flush(detail(0, false));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Aucun déblocage ni remboursement ne compte dans l\'encours');
  });

  it('état d\'erreur : message et bouton « Réessayer » qui relance le chargement', () => {
    ouvrir();
    demande().flush({ message: 'x' }, { status: 500, statusText: 'Erreur' });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Impossible de charger l\'encours de ce crédit.');

    const bouton: HTMLButtonElement = Array.from<HTMLButtonElement>(fixture.nativeElement.querySelectorAll('button'))
      .find(b => b.textContent?.includes('Réessayer'))!;
    bouton.click();
    demande().flush(detail(200000));
    fixture.detectChanges();
    expect(component.erreur).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('Total = encours');
  });

  it('changer la vue garde la consultation dans l\'adresse et recharge', () => {
    ouvrir();
    demande().flush(detail(200000));
    const nav = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    component.payeSeulement = true;
    component.dateReference = new Date(2026, 3, 15);
    component.onConsultationChange();

    expect(nav).toHaveBeenCalledWith([], jasmine.objectContaining({
      queryParams: { dateReference: '2026-04-15', payeSeulement: true }, replaceUrl: true,
    }));
    const req = demande();
    expect(req.request.params.get('payeSeulement')).toBe('true');
    req.flush(detail(300000));
  });
});
