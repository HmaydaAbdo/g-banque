import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DisponibiliteLigne, StatutDemande } from '../../dtos/circuit-demande.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { ValidationDafComponent } from './validation-daf.component';

function demande(id: number, montant: number, statut: StatutDemande = 'A_VALIDER_DAF'): DemandeCautionResponseDto {
  return { id, statut, typeCaution: 'PROVISOIRE', referenceContexte: `AO ${id}`, nomMarche: `Objet ${id}`, montantCaution: montant,
    dateSouhaitee: '2026-12-01', modeleCaution: 'STANDARD', banqueId: null, banqueNom: null, validationDtPar: 'dt.marches',
    validationDtLe: '2026-12-02T09:00:00Z' } as unknown as DemandeCautionResponseDto;
}

function ligne(demandeId: number, avant: number, montant: number): DisponibiliteLigne {
  return { demandeId, banqueId: 1, banqueNom: 'BP', ligneTrouvee: true, typeLigne: 'GENERALE', natureLibelle: 'Cautions Provisoires', plafond: 1000, encoursActuel: 0,
    disponibleAvant: avant, montantDemande: montant, disponibleApres: avant - montant, depassement: avant - montant < 0, message: avant - montant < 0 ? 'Dépassement' : null };
}

describe('ValidationDafComponent', () => {
  let circuit: jasmine.SpyObj<CircuitDemandeService>;
  let demandes: Record<number, DemandeCautionResponseDto>;

  const creer = (ids = '1,2') => {
    TestBed.configureTestingModule({
      imports: [ValidationDafComponent],
      providers: [
        provideRouter([]), MessageService,
        { provide: CircuitDemandeService, useValue: circuit },
        { provide: DemandeCautionService, useValue: { consulter: (id: number) => of(demandes[id]) } },
        { provide: BanqueService, useValue: { getAllBanques: () => of({ content: [{ id: 1, nom: 'BP' }, { id: 2, nom: 'BMCE' }], page: { totalElements: 2 } }) } },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap({ ids }) } } },
      ],
    });
    const fixture = TestBed.createComponent(ValidationDafComponent);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => {
    circuit = jasmine.createSpyObj<CircuitDemandeService>('CircuitDemandeService', ['disponibilites', 'validerParDaf', 'refuserParDaf']);
    demandes = { 1: demande(1, 800), 2: demande(2, 500) };
  });

  it('calcule la ligne à chaque choix et signale le dépassement sans bloquer', () => {
    circuit.disponibilites.and.returnValue(of([ligne(1, 1000, 800), ligne(2, 200, 500)]));
    const fixture = creer();
    const c = fixture.componentInstance;
    expect(circuit.disponibilites).not.toHaveBeenCalled(); // aucune banque choisie : rien à calculer

    c.choisir(c.demandes[0], 1);
    c.choisir(c.demandes[1], 1);
    expect(circuit.disponibilites.calls.mostRecent().args[0]).toEqual([{ demandeId: 1, banqueId: 1 }, { demandeId: 2, banqueId: 1 }]);
    expect(c.nbChoisies).toBe(2);
    expect(c.nbDepassements).toBe(1);

    c.aller(1);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Dépassement');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('dt.marches');
  });

  it('valider reste impossible tant qu’une banque manque, puis valide tout et revient à la liste', () => {
    circuit.disponibilites.and.returnValue(of([ligne(1, 1000, 800)]));
    circuit.validerParDaf.and.returnValue(of([demandes[1], demandes[2]]));
    const fixture = creer();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const c = fixture.componentInstance;
    c.choisir(c.demandes[0], 2);
    c.aller(2);
    fixture.detectChanges();
    const valider = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('footer.nav button'))
      .find(b => b.textContent?.includes('Valider')) as HTMLButtonElement;
    expect(valider.disabled).toBeTrue();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('1 banque reste à choisir');

    c.choisir(c.demandes[1], 1);
    fixture.detectChanges();
    expect(valider.disabled).toBeFalse();
    valider.click();
    expect(circuit.validerParDaf).toHaveBeenCalledOnceWith([{ demandeId: 1, banqueId: 2 }, { demandeId: 2, banqueId: 1 }]);
    expect(navigate).toHaveBeenCalledWith(['/portail/demandes-caution']);
  });

  it('refuser envoie le motif pour toutes les demandes', () => {
    circuit.refuserParDaf.and.returnValue(of([demandes[1], demandes[2]]));
    const fixture = creer();
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.componentInstance.refuser('Plafond atteint');
    expect(circuit.refuserParDaf).toHaveBeenCalledOnceWith([1, 2], 'Plafond atteint');
  });

  it('refuse la page si une demande n’est plus « À valider DAF »', () => {
    demandes[2] = demande(2, 500, 'A_VALIDER_DT');
    const fixture = creer();
    expect(fixture.componentInstance.erreur).toContain('DC-2');
    expect(fixture.componentInstance.demandes.length).toBe(0);
  });

  it('sans demande choisie : message d’erreur', () => {
    const fixture = creer('');
    expect(fixture.componentInstance.erreur).toContain('Sélectionnez entre 1 et 50');
  });
});
