import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { DisponibiliteLigne, StatutDemande } from '../../dtos/circuit-demande.dto';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { AValiderComponent } from './a-valider.component';

function demande(id: number, montant: number, statut: StatutDemande): DemandeCautionResponseDto {
  return { id, statut, typeCaution: 'PROVISOIRE', referenceContexte: `AO ${id}`, nomMarche: `Objet ${id}`, maitreOuvrage: 'ANP', montantCaution: montant,
    dateSouhaitee: '2026-12-10', dateOuverture: null, compteARebours: null, modeCaution: 'STANDARD', modeleCaution: 'STANDARD', modeDepot: 'PHYSIQUE',
    banqueId: null, banqueNom: null, validationDtPar: 'dt.marches', validationDtLe: '2026-12-02T09:00:00Z' } as unknown as DemandeCautionResponseDto;
}

function ligne(demandeId: number, avant: number, montant: number): DisponibiliteLigne {
  return { demandeId, banqueId: 1, banqueNom: 'BP', ligneTrouvee: true, typeLigne: 'GENERALE', natureLibelle: 'Cautions Provisoires', plafond: 1000, encoursActuel: 1000 - avant,
    disponibleAvant: avant, montantDemande: montant, disponibleApres: avant - montant, depassement: avant - montant < 0, message: null };
}

const PROFILS: Record<string, string[]> = { dt: ['MARCHES:DIRECTOR'], daf: ['Finance:DIRECTOR'], deux: ['MARCHES:DIRECTOR', 'Finance:DIRECTOR'], agent: [] };

describe('AValiderComponent — écran « À valider » (GBAN-78)', () => {
  let circuit: jasmine.SpyObj<CircuitDemandeService>;
  let service: jasmine.SpyObj<DemandeCautionService>;

  const creer = (profil: string, params: Record<string, string> = {}, preparer: () => void = () => {}) => {
    circuit = jasmine.createSpyObj<CircuitDemandeService>('CircuitDemandeService', ['disponibilites', 'validerParDt', 'validerParDaf', 'refuserParDt', 'refuserParDaf', 'telechargerDocument']);
    circuit.validerParDt.and.returnValue(of([demande(1, 800, 'A_VALIDER_DAF')]));
    circuit.validerParDaf.and.returnValue(of([demande(1, 800, 'A_DEPOSER_PORTAIL')]));
    circuit.refuserParDt.and.returnValue(of([demande(1, 800, 'REFUSEE'), demande(2, 500, 'REFUSEE')]));
    circuit.disponibilites.and.callFake(affectations => of(affectations.map((a, i) => i === 0 ? ligne(a.demandeId, 1000, 800) : ligne(a.demandeId, 200, 500))));
    service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['lister']);
    service.lister.and.callFake(((statut: StatutDemande) => of({ content: [demande(1, 800, statut), demande(2, 500, statut)], totalElements: 2 })) as never);
    preparer();
    TestBed.configureTestingModule({
      imports: [AValiderComponent],
      providers: [
        provideRouter([]), MessageService,
        { provide: CircuitDemandeService, useValue: circuit },
        { provide: DemandeCautionService, useValue: service },
        { provide: BanqueService, useValue: { getAllBanques: () => of({ content: [{ id: 1, nom: 'BP' }, { id: 2, nom: 'BMCE' }] }) } },
        { provide: AuthService, useValue: { isSystemAdmin: () => false, hasDepartmentRole: (dep: string, role: string) => PROFILS[profil].includes(`${dep}:${role}`) } },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(params) } } },
      ],
    });
    const fixture = TestBed.createComponent(AValiderComponent);
    fixture.detectChanges();
    return fixture;
  };

  const texte = (el: HTMLElement) => el.textContent?.replace(/\s+/g, ' ') ?? '';
  const bouton = (el: HTMLElement, libelle: string) =>
    Array.from(el.querySelectorAll<HTMLButtonElement>('footer.decision button')).find(b => b.textContent?.includes(libelle))!;
  const accepter = (fixture: ReturnType<typeof creer>) => {
    const confirmation = fixture.debugElement.injector.get(ConfirmationService);
    return spyOn(confirmation, 'confirm').and.callFake(options => { options.accept?.(); return confirmation; });
  };

  it('sans rôle de direction : aucun chargement, un message l’explique', () => {
    const fixture = creer('agent');
    expect(service.lister).not.toHaveBeenCalled();
    expect(texte(fixture.nativeElement)).toContain('réservée aux directions');
  });

  it('DT : charge les « À valider DT », rien de coché, puis valide la sélection après confirmation', () => {
    const fixture = creer('dt');
    const el = fixture.nativeElement as HTMLElement;
    expect(service.lister).toHaveBeenCalledWith('A_VALIDER_DT', '', 0, 50);
    expect(el.querySelector('.directions')).toBeNull();
    expect(bouton(el, 'Valider la demande').disabled).toBeTrue();

    fixture.componentInstance.basculerTout();
    fixture.detectChanges();
    expect(texte(el)).toContain('2 demandes cochées');
    expect(texte(el)).toContain('Total 1,300.00 MAD');
    const confirmer = accepter(fixture);
    bouton(el, 'Valider les 2 demandes').click();
    expect(confirmer.calls.mostRecent().args[0].message).toContain('Direction financière');
    expect(circuit.validerParDt).toHaveBeenCalledOnceWith([1, 2]);
    expect(fixture.componentInstance.coches.size).toBe(0);
    expect(service.lister).toHaveBeenCalledTimes(2);
    expect(circuit.disponibilites).not.toHaveBeenCalled();
  });

  it('DT : le refus en masse envoie le motif', () => {
    const fixture = creer('dt', { ids: '1,2,99' });
    expect([...fixture.componentInstance.coches]).toEqual([1, 2]);
    fixture.componentInstance.ouvrirRefus(fixture.componentInstance.idsCoches());
    fixture.componentInstance.refuser('Hors budget');
    expect(circuit.refuserParDt).toHaveBeenCalledOnceWith([1, 2], 'Hors budget');
    expect(fixture.componentInstance.refusOuvert).toBeFalse();
  });

  it('DAF : choisir une banque coche la ligne et calcule ; valider reste grisé tant qu’une banque manque', () => {
    const fixture = creer('daf', { direction: 'daf', ids: '1,2' });
    const c = fixture.componentInstance;
    const el = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    expect(circuit.disponibilites).not.toHaveBeenCalled();
    expect(texte(el)).toContain('2 banques à choisir');
    expect(bouton(el, 'Valider les 2 demandes').disabled).toBeTrue();

    c.choisirBanque(c.demandes[0], 1);
    c.choisirBanque(c.demandes[1], 2);
    fixture.detectChanges();
    expect(circuit.disponibilites.calls.mostRecent().args[0]).toEqual([{ demandeId: 1, banqueId: 1 }, { demandeId: 2, banqueId: 2 }]);
    expect(c.nbDepassements).toBe(1);
    expect(texte(el)).toContain('Dépassement de 300.00');
    expect(texte(el)).toContain('1 dépassement de plafond (non bloquant)');
    expect(bouton(el, 'Valider les 2 demandes').disabled).toBeFalse();

    (el.querySelector('.jauge') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(texte(el.querySelector('tr.detail') as HTMLElement)).toContain('Disponible avant');

    accepter(fixture);
    bouton(el, 'Valider les 2 demandes').click();
    expect(circuit.validerParDaf).toHaveBeenCalledOnceWith([{ demandeId: 1, banqueId: 1 }, { demandeId: 2, banqueId: 2 }]);
  });

  it('DAF : une demande décochée sort du calcul de la ligne', () => {
    const fixture = creer('daf');
    const c = fixture.componentInstance;
    c.choisirBanque(c.demandes[0], 1);
    c.choisirBanque(c.demandes[1], 1);
    c.basculer(c.demandes[0]);
    expect(circuit.disponibilites.calls.mostRecent().args[0]).toEqual([{ demandeId: 2, banqueId: 1 }]);
    expect(c.ligne(1)).toBeUndefined();
  });

  it('les parts de la barre : encours, demande dans le plafond, dépassement', () => {
    const c = creer('daf').componentInstance;
    expect(c.parts(ligne(1, 1000, 250))).toEqual({ encours: 0, demande: 25, depassement: 0 });
    const trop = c.parts(ligne(1, 200, 450));
    expect(trop.encours).toBeCloseTo(64);
    expect(trop.demande).toBeCloseTo(16);
    expect(trop.depassement).toBeCloseTo(20);
    const dejaDepassee = c.parts(ligne(1, -500, 100));
    expect(dejaDepassee.encours).toBeCloseTo(62.5);
    expect(dejaDepassee.demande).toBe(0);
    expect(dejaDepassee.depassement).toBeCloseTo(37.5);
  });

  it('deux directions : on passe de la DT à la DAF', () => {
    const fixture = creer('deux');
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const boutons = fixture.nativeElement.querySelectorAll('.directions button') as NodeListOf<HTMLButtonElement>;
    expect(boutons.length).toBe(2);
    boutons[1].click();
    expect(fixture.componentInstance.direction).toBe('daf');
    expect(service.lister.calls.mostRecent().args[0]).toBe('A_VALIDER_DAF');
  });

  it('liste vide : « Rien à valider »', () => {
    const fixture = creer('dt', {}, () => service.lister.and.returnValue(of({ content: [], totalElements: 0 }) as never));
    expect(texte(fixture.nativeElement)).toContain('Rien à valider');
  });

  it('échec du chargement : erreur et « Réessayer »', () => {
    const fixture = creer('dt', {}, () => service.lister.and.returnValue(throwError(() => new Error('500'))));
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('n’ont pas pu être chargées');
    service.lister.and.returnValue(of({ content: [demande(1, 800, 'A_VALIDER_DT')], totalElements: 1 }) as never);
    (el.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('tr.demande').length).toBe(1);
  });
});
