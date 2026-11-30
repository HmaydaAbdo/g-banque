import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { CalendrierJoursFeries, ImpactJoursFeries, JourFerie } from '../../dtos/JoursFeries';
import { JoursFeriesCautionComponent, lignesParDate, versDate, versIso } from './jours-feries-caution.component';

const jour = (j: Partial<JourFerie>): JourFerie => ({
  date: '2027-01-01', libelle: 'Nouvel an', type: 'CIVILE', statut: 'AUTOMATIQUE', feteId: 1, anneeHegire: null,
  premierJour: '2027-01-01', premierJourEstime: '2027-01-01', nombreJours: 1, ponctuelId: null, ...j,
});

const FITR = jour({ date: '2027-03-09', libelle: 'Aïd Al Fitr (1er jour)', type: 'RELIGIEUSE', statut: 'ESTIMEE', feteId: 12,
  anneeHegire: 1448, premierJour: '2027-03-09', premierJourEstime: '2027-03-09', nombreJours: 2 });

/** Le composant affiche l'année en cours à l'ouverture. */
const ANNEE = new Date().getFullYear();

const CALENDRIER: CalendrierJoursFeries = {
  annee: ANNEE,
  enregistreeLe: '2027-01-01T00:05:00',
  nombreWeekEnds: 104,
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

const CHANGEMENT = { demandeId: 58, referenceContexte: 'AO-0412/2027', dateOuverture: '2027-03-11', ancienneDate: '2027-03-04', nouvelleDate: '2027-03-05' };

describe('JoursFeriesCautionComponent (GBAN-82, GBAN-89)', () => {
  let service: jasmine.SpyObj<ParametresCautionService>;
  let messages: jasmine.SpyObj<MessageService>;

  const creer = (admin: boolean, options: { echec?: boolean; calendrier?: CalendrierJoursFeries; impact?: ImpactJoursFeries } = {}) => {
    service = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService',
      ['getJoursFeries', 'confirmerFete', 'ajouterJourFerie', 'retirerJourFerie', 'reglerFetes']);
    messages = jasmine.createSpyObj<MessageService>('MessageService', ['add']);
    service.getJoursFeries.and.returnValue(options.echec ? throwError(() => new Error('réseau')) : of(options.calendrier ?? CALENDRIER));
    const impact = of(options.impact ?? { changements: [CHANGEMENT] });
    service.confirmerFete.and.returnValue(impact);
    service.ajouterJourFerie.and.returnValue(impact);
    service.retirerJourFerie.and.returnValue(impact);
    service.reglerFetes.and.returnValue(impact);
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

  it('regroupe par date, signale le week-end, compte les dates à confirmer et affiche l’enregistrement de l’année', () => {
    const lignes = lignesParDate(CALENDRIER.jours);
    expect(lignes.map(l => l.date)).toEqual(['2027-01-01', '2027-03-09', '2027-03-10', '2027-08-14', '2027-12-31']);
    expect(lignes[3].jours.length).toBe(2);
    expect(lignes[3].weekEnd).toBeTrue();
    expect(lignes[1].weekEnd).toBeFalse();
    expect(versIso(versDate('2027-03-09'))).toBe('2027-03-09');

    const fixture = creer(true);
    const c = fixture.componentInstance;
    expect(c.aConfirmer).toBe(3);
    expect(c.types(lignes[3])).toBe('Civile, Religieuse');
    expect(c.libelles(lignes[3])).toBe('Allégeance d’Oued Ed-Dahab, Aïd Al Mawlid (1er jour)');
    const texte = (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');
    expect(texte).toContain('enregistrée le 01/01/2027 à 00:05');
    expect(texte).toContain('104 samedis et dimanches');
    expect(texte).toContain('5 jours fériés');
    expect(texte).toContain('3 dates à confirmer');
  });

  it('année non enregistrée : le calendrier calculé est annoncé comme tel', () => {
    const fixture = creer(false, { calendrier: { ...CALENDRIER, enregistreeLe: null, nombreWeekEnds: 0 } });
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('n’est pas encore enregistrée');
  });

  it('administrateur : confirmer une fête enregistre aussitôt, puis liste les dates souhaitées recalculées', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    c.ouvrirConfirmation(FITR);
    expect(c.titreDialogue).toBe('Aïd Al Fitr 2027 : confirmer ou corriger');
    expect(c.confirmationForm.value.premierJour).toEqual(versDate('2027-03-09'));

    c.confirmationForm.setValue({ premierJour: versDate('2027-03-10') });
    expect(c.dernierJour).toEqual(versDate('2027-03-11'));
    c.enregistrer();
    expect(service.confirmerFete).toHaveBeenCalledOnceWith({ feteId: 12, anneeHegire: 1448, premierJour: '2027-03-10' });
    expect(c.dialogueVisible).toBeFalse();
    expect(c.resultatVisible).toBeTrue();
    expect(c.changements).toEqual([CHANGEMENT]);
    expect(messages.add).not.toHaveBeenCalled();
    expect(service.getJoursFeries).toHaveBeenCalledTimes(2);
  });

  it('administrateur : sans date changée, un simple message ; ajout refusé sans libellé', () => {
    const fixture = creer(true, { impact: { changements: [] } });
    const c = fixture.componentInstance;
    c.ouvrirAjout();
    c.ajoutForm.setValue({ date: versDate('2027-12-31'), libelle: '   ' });
    c.enregistrer();
    expect(service.ajouterJourFerie).not.toHaveBeenCalled();

    c.ajoutForm.setValue({ date: versDate('2027-12-31'), libelle: ' Pont ' });
    c.enregistrer();
    expect(service.ajouterJourFerie).toHaveBeenCalledOnceWith({ date: '2027-12-31', libelle: 'Pont' });
    expect(c.resultatVisible).toBeFalse();
    expect(messages.add).toHaveBeenCalledWith(jasmine.objectContaining({ detail: 'Jours non ouvrés enregistrés : aucune date souhaitée ne change.' }));
  });

  it('administrateur : retrait d’un jour ajouté ; réglage d’une fête par son bouton, envoyé avec les autres fêtes', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    c.ouvrirRetrait(CALENDRIER.jours[5]);
    c.enregistrer();
    expect(service.retirerJourFerie).toHaveBeenCalledOnceWith(7);

    c.ouvrirFete(CALENDRIER.fetes[1]);
    expect(c.saisieValide).toBeFalse(); // rien de changé
    c.feteEnCours!.nombreJours = 6;
    expect(c.saisieValide).toBeFalse(); // hors bornes
    c.feteEnCours!.nombreJours = 3;
    expect(c.saisieValide).toBeTrue();
    expect(c.fetes[1].nombreJours).toBe(2); // la fête affichée ne bouge pas avant l'enregistrement
    c.enregistrer();
    expect(service.reglerFetes).toHaveBeenCalledOnceWith(
      [{ id: 5, active: true, nombreJours: 1 }, { id: 12, active: true, nombreJours: 3 }]);
  });

  it('Finance ou Marchés : lecture seule, sans bouton d’action', () => {
    const fixture = creer(false);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Aïd Al Fitr (1er jour)');
    expect(hote.textContent).not.toContain('Ajouter un jour férié');
    expect(hote.querySelector('[aria-label^="Confirmer ou corriger"]')).toBeNull();
    expect(hote.querySelector('[aria-label^="Modifier"]')).toBeNull();
    expect(hote.textContent).toContain('Lecture seule');
  });

  it('échec du chargement : message et bouton Réessayer', () => {
    const fixture = creer(true, { echec: true });
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Les jours fériés n’ont pas pu être chargés.');
    service.getJoursFeries.and.returnValue(of(CALENDRIER));
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.erreur).toBeFalse();
    expect(fixture.componentInstance.lignes.length).toBe(5);
  });

  it('liste vide : le message de liste vide s’affiche', () => {
    const fixture = creer(true, { calendrier: { ...CALENDRIER, jours: [] } });
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(`Aucun jour férié en ${ANNEE}`);
  });
});
