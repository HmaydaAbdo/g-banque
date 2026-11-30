import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { CautionCommissionConfigService } from '../../service/caution-commission-config.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { OngletCommissionsCautionComponent } from './onglet-commissions-caution.component';

const PARAMETRES = { delaiJoursOuvres: 3, tauxTvaCommission: 10, dateModification: '2026-11-30T10:00:00Z' };
const REGLE = { id: 4, banqueId: 2, banqueNom: 'AWB', montantMinimum: 250, diviseur: 36000 };
const page = <T>(content: T[]) => ({ content, page: { size: 1000, number: 0, totalElements: content.length, totalPages: 1 } });

describe('OngletCommissionsCautionComponent (GBAN-83)', () => {
  let parametres: jasmine.SpyObj<ParametresCautionService>;
  let regles: jasmine.SpyObj<CautionCommissionConfigService>;

  const creer = (admin: boolean, options: { echecRegles?: boolean; sansRegle?: boolean } = {}) => {
    parametres = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService', ['getParametres', 'modifierTauxTva']);
    parametres.getParametres.and.returnValue(of(PARAMETRES));
    parametres.modifierTauxTva.and.callFake(dto => of({ ...PARAMETRES, tauxTvaCommission: dto.tauxTvaCommission }));
    regles = jasmine.createSpyObj<CautionCommissionConfigService>('CautionCommissionConfigService', ['findAll', 'create', 'update', 'delete']);
    regles.findAll.and.returnValue(options.echecRegles ? throwError(() => new Error('réseau')) : of(page(options.sansRegle ? [] : [REGLE])) as any);
    regles.create.and.returnValue(of({ ...REGLE, id: 5, banqueId: 3, banqueNom: 'BP' }));
    const banques = jasmine.createSpyObj<BanqueService>('BanqueService', ['getAllBanques']);
    banques.getAllBanques.and.returnValue(of(page([{ id: 2, nom: 'AWB' }, { id: 3, nom: 'BP' }])) as any);
    TestBed.configureTestingModule({
      imports: [OngletCommissionsCautionComponent, NoopAnimationsModule],
      providers: [
        { provide: ParametresCautionService, useValue: parametres },
        { provide: CautionCommissionConfigService, useValue: regles },
        { provide: BanqueService, useValue: banques },
        { provide: AuthService, useValue: { isSystemAdmin: () => admin } },
        { provide: MessageService, useValue: jasmine.createSpyObj('MessageService', ['add']) },
      ],
    });
    const fixture = TestBed.createComponent(OngletCommissionsCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('administrateur : taux de TVA de 0 à 100 %, enregistré seulement s’il est valide', () => {
    const c = creer(true).componentInstance;
    expect(c.tvaForm.value.tauxTvaCommission).toBe(10);
    c.tvaForm.setValue({ tauxTvaCommission: 101 });
    c.enregistrerTva();
    expect(parametres.modifierTauxTva).not.toHaveBeenCalled();
    c.tvaForm.setValue({ tauxTvaCommission: 7.5 });
    c.enregistrerTva();
    expect(parametres.modifierTauxTva).toHaveBeenCalledOnceWith({ tauxTvaCommission: 7.5 });
    expect(c.tauxTva).toBe(7.5);
  });

  it('administrateur : seules les banques sans règle sont proposées à l’ajout', () => {
    const c = creer(true).componentInstance;
    expect(c.banquesSansRegle.map(b => b.nom)).toEqual(['BP']);
    c.ouvrirCreation();
    c.regleForm.setValue({ banqueId: 3, montantMinimum: 0, diviseur: 36000 });
    c.enregistrerRegle();
    expect(regles.create).toHaveBeenCalledOnceWith({ banqueId: 3, montantMinimum: 0, diviseur: 36000 });
    expect(regles.findAll).toHaveBeenCalledTimes(2);
  });

  it('Finance ou Marchés : taux et règles en lecture seule, sans action', () => {
    const fixture = creer(false);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('10 %');
    expect(hote.textContent).toContain('AWB');
    expect(hote.querySelector('p-inputnumber')).toBeNull();
    expect(hote.textContent).not.toContain('Ajouter une règle');
    expect(hote.querySelector('[aria-label^="Supprimer"]')).toBeNull();
  });

  it('états de la liste : vide puis erreur avec Réessayer', () => {
    let hote = creer(true, { sansRegle: true }).nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Aucune règle de commission');
    TestBed.resetTestingModule();
    const fixture = creer(true, { echecRegles: true });
    hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Les règles n’ont pas pu être chargées.');
    regles.findAll.and.returnValue(of(page([REGLE])) as any);
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.regles.length).toBe(1);
  });
});
