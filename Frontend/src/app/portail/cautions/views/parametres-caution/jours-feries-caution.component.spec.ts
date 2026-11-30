import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { CalendrierJoursFeries, JourFerie } from '../../dtos/JoursFeries';
import { JoursFeriesCautionComponent, lignesParDate, versDate, versIso } from './jours-feries-caution.component';

const jour = (j: Partial<JourFerie>): JourFerie => ({
  date: '2027-01-01', libelle: 'Nouvel an', type: 'CIVILE', statut: 'AUTOMATIQUE', feteId: 1, anneeHegire: null,
  premierJour: '2027-01-01', premierJourEstime: '2027-01-01', nombreJours: 1, ponctuelId: null, ...j,
});

const FITR = jour({ date: '2027-03-09', libelle: 'Aïd Al Fitr (1er jour)', type: 'RELIGIEUSE', statut: 'ESTIMEE', feteId: 12,
  anneeHegire: 1448, premierJour: '2027-03-09', premierJourEstime: '2027-03-09', nombreJours: 2 });

const CALENDRIER: CalendrierJoursFeries = {
  annee: 2027,
  jours: [
    jour({}),
    FITR,
    { ...FITR, date: '2027-03-10', libelle: 'Aïd Al Fitr (2e jour)' },
    jour({ date: '2027-08-14', libelle: 'Allégeance d’Oued Ed-Dahab', feteId: 6 }),
    jour({ date: '2027-08-14', libelle: 'Aïd Al Mawlid (1er jour)', type: 'RELIGIEUSE', statut: 'ESTIMEE', feteId: 15, anneeHegire: 1449, nombreJours: 2 }),
    jour({ date: '2027-12-31', libelle: 'Pont de fin d’année', type: null, statut: 'AJOUTE', feteId: null, ponctuelId: 7, nombreJours: null }),
  ],
  fetes: [
    { id: 5, libelle: 'Fête du Trône', type: 'CIVILE', repere: '30 juillet', nombreJours: 1, active: true },
    { id: 12, libelle: 'Aïd Al Fitr', type: 'RELIGIEUSE', repere: '1er Chawwal', nombreJours: 2, active: true },
  ],
};

const IMPACT = {
  enregistre: false,
  changements: [{ demandeId: 58, referenceContexte: 'AO-0412/2027', dateOuverture: '2027-03-11', ancienneDate: '2027-03-04', nouvelleDate: '2027-03-05' }],
};

describe('JoursFeriesCautionComponent (GBAN-82)', () => {
  let service: jasmine.SpyObj<ParametresCautionService>;
  let messages: jasmine.SpyObj<MessageService>;

  const creer = (admin: boolean, echec = false) => {
    service = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService',
      ['getJoursFeries', 'confirmerFete', 'ajouterJourFerie', 'retirerJourFerie', 'reglerFetes']);
    messages = jasmine.createSpyObj<MessageService>('MessageService', ['add']);
    service.getJoursFeries.and.returnValue(echec ? throwError(() => new Error('réseau')) : of(CALENDRIER));
    const reponse = (apercu: boolean) => of({ ...IMPACT, enregistre: !apercu });
    service.confirmerFete.and.callFake((_dto, apercu) => reponse(apercu));
    service.ajouterJourFerie.and.callFake((_dto, apercu) => reponse(apercu));
    service.retirerJourFerie.and.callFake((_id, apercu) => reponse(apercu));
    service.reglerFetes.and.callFake((_r, apercu) => reponse(apercu));
    TestBed.configureTestingModule({
      imports: [JoursFeriesCautionComponent, NoopAnimationsModule],
      providers: [
        { provide: ParametresCautionService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => admin } },
        { provide: MessageService, useValue: messages },
      ],
    });
    const fixture = TestBed.createComponent(JoursFeriesCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('regroupe par date, signale le week-end et compte les dates à confirmer', () => {
    const lignes = lignesParDate(CALENDRIER.jours);
    expect(lignes.map(l => l.date)).toEqual(['2027-01-01', '2027-03-09', '2027-03-10', '2027-08-14', '2027-12-31']);
    expect(lignes[3].jours.length).toBe(2);
    expect(lignes[3].weekEnd).toBeTrue();
    expect(lignes[1].weekEnd).toBeFalse();
    expect(versIso(versDate('2027-03-09'))).toBe('2027-03-09');

    const fixture = creer(true);
    const c = fixture.componentInstance;
    expect(c.aConfirmer).toBe(3);
    expect(c.types(lignes[3])).toBe('Civile · Religieuse');
    expect(c.libelles(lignes[3])).toBe('Allégeance d’Oued Ed-Dahab · Aïd Al Mawlid (1er jour)');
  });

  it('administrateur : confirmer une fête passe par l’aperçu puis recalcule', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    c.ouvrirConfirmation(FITR);
    expect(c.titreDialogue).toBe('Aïd Al Fitr 2027 : confirmer ou corriger');
    expect(c.confirmationForm.value.premierJour).toEqual(versDate('2027-03-09'));

    c.confirmationForm.setValue({ premierJour: versDate('2027-03-10') });
    c.apercu();
    expect(service.confirmerFete).toHaveBeenCalledOnceWith({ feteId: 12, anneeHegire: 1448, premierJour: '2027-03-10' }, true);
    expect(c.impact?.changements.length).toBe(1);
    expect(c.dernierJour).toEqual(versDate('2027-03-11'));

    c.enregistrer();
    expect(service.confirmerFete).toHaveBeenCalledWith({ feteId: 12, anneeHegire: 1448, premierJour: '2027-03-10' }, false);
    expect(c.dialogueVisible).toBeFalse();
    expect(messages.add).toHaveBeenCalledWith(jasmine.objectContaining({ detail: 'Jours fériés enregistrés : 1 date souhaitée recalculée.' }));
    expect(service.getJoursFeries).toHaveBeenCalledTimes(2);
  });

  it('administrateur : une nouvelle saisie rend l’aperçu caduc ; ajout refusé sans libellé', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    c.ouvrirAjout();
    c.ajoutForm.setValue({ date: versDate('2027-12-31'), libelle: '   ' });
    c.apercu();
    expect(service.ajouterJourFerie).not.toHaveBeenCalled();

    c.ajoutForm.setValue({ date: versDate('2027-12-31'), libelle: ' Pont ' });
    c.apercu();
    expect(service.ajouterJourFerie).toHaveBeenCalledOnceWith({ date: '2027-12-31', libelle: 'Pont' }, true);
    expect(c.impact).not.toBeNull();
    c.ajoutForm.controls.libelle.setValue('Pont de fin d’année');
    expect(c.impact).toBeNull();
  });

  it('administrateur : retrait d’un jour ajouté et réglage des fêtes montrent l’effet dès l’ouverture', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    c.ouvrirRetrait(CALENDRIER.jours[5]);
    expect(service.retirerJourFerie).toHaveBeenCalledOnceWith(7, true);

    expect(c.fetesModifiees).toBeFalse();
    c.reglages[1].nombreJours = 3;
    c.reglages[0].active = false;
    expect(c.fetesModifiees).toBeTrue();
    c.ouvrirReglageFetes();
    expect(service.reglerFetes).toHaveBeenCalledOnceWith(
      [{ id: 5, active: false, nombreJours: 1 }, { id: 12, active: true, nombreJours: 3 }], true);
    c.reglages[1].nombreJours = 6;
    expect(c.fetesValides).toBeFalse();
  });

  it('Finance ou Marchés : lecture seule, sans action ni case à cocher', () => {
    const fixture = creer(false);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Aïd Al Fitr (1er jour)');
    expect(hote.textContent).not.toContain('Confirmer ou corriger');
    expect(hote.textContent).not.toContain('Ajouter un jour férié');
    expect(hote.querySelector('p-checkbox')).toBeNull();
    expect(hote.querySelector('p-inputnumber')).toBeNull();
  });

  it('échec du chargement : message et bouton Réessayer', () => {
    const fixture = creer(true, true);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Les jours fériés n’ont pas pu être chargés.');
    service.getJoursFeries.and.returnValue(of(CALENDRIER));
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.erreur).toBeFalse();
    expect(fixture.componentInstance.lignes.length).toBe(5);
  });
});
