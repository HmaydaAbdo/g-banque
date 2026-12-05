import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { of } from 'rxjs';
import { LigneBrouillon, LigneImport } from '../../dtos/demande-caution-import.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { DemandeCautionImportComponent } from './demande-caution-import.component';

const dans = (jours: number): string => {
  const date = new Date();
  date.setDate(date.getDate() + jours);
  return date.toLocaleDateString('en-CA');
};

const origine = (numero: number, ouverture: string | null, souhaitee: string | null = dans(5)): LigneImport => ({
  ligne: numero, numeroAppelOffres: `AO-${numero}/2026`, objet: 'Travaux', budget: 1000000, villeExecution: 'Rabat',
  dateOuverture: ouverture, maitreOuvrage: 'DPETL', montantDemande: 20000, dateSouhaitee: souhaitee,
  anomalies: [], corrections: [], doublon: null,
});

const brouillon = (source: LigneImport, choix: Partial<LigneBrouillon> = {}): LigneBrouillon => ({
  origine: source, exclue: false, decisionDoublon: 'garder', referenceDecidee: null,
  referenceContexte: source.numeroAppelOffres, nomMarche: source.objet, montantMarche: source.budget,
  villeExecution: source.villeExecution, dateOuverture: source.dateOuverture, maitreOuvrage: source.maitreOuvrage,
  montantCaution: source.montantDemande, dateSouhaitee: source.dateSouhaitee, modeleCaution: 'STANDARD',
  modeDepot: 'ELECTRONIQUE', exemple: null, ...choix,
});

describe('DemandeCautionImportComponent', () => {
  let service: jasmine.SpyObj<DemandeCautionService>;

  const creer = () => {
    try { sessionStorage.clear(); } catch { /* stockage indisponible */ }
    service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['proposerDateSouhaitee', 'controlerLot', 'creerLot']);
    service.proposerDateSouhaitee.and.callFake(ouverture => of({
      dateSouhaitee: ouverture === dans(10) ? dans(7) : dans(1), urgente: ouverture !== dans(10), delaiJoursOuvres: 3,
      compteARebours: { jours: [4, 9, 10].find(j => dans(j) === ouverture) ?? 0, urgence: ouverture === dans(10) ? 'DANS_LES_DELAIS' : 'URGENTE' },
    }));
    TestBed.configureTestingModule({
      imports: [DemandeCautionImportComponent, NoopAnimationsModule],
      providers: [provideRouter([]), { provide: DemandeCautionService, useValue: service }, { provide: CircuitDemandeService, useValue: {} }],
    });
    const fixture = TestBed.createComponent(DemandeCautionImportComponent);
    return { fixture, composant: fixture.componentInstance };
  };

  const etape3 = (lignes: LigneBrouillon[]) => {
    const { fixture, composant } = creer();
    composant.resultat = { lignes: lignes.map(l => l.origine), lignesExemplesIgnorees: 0, delaiJoursOuvres: 3 };
    composant.lignes = lignes;
    composant.aller(3);
    fixture.detectChanges();
    return { fixture, composant, el: fixture.nativeElement as HTMLElement };
  };

  it('GBAN-73 : une ligne sans mode de dépôt reste incomplète, aucun mode n’est proposé par défaut', () => {
    const { composant } = creer();
    expect(composant.erreursLigne(brouillon(origine(5, dans(9)), { modeDepot: null })))
      .toEqual(['Choisissez le mode de dépôt (électronique ou physique).']);
    expect(composant.libelleDepot('ELECTRONIQUE')).toBe('Électronique (portail)');
    expect(composant.libelleDepot(null)).toBe('Mode à choisir');
  });

  it('GBAN-74 : chaque ligne envoyée au serveur est une caution provisoire, sans marché G-Banque', () => {
    const { composant } = creer();
    composant.resultat = { lignes: [], lignesExemplesIgnorees: 0, delaiJoursOuvres: 3 };
    composant.lignes = [brouillon(origine(5, dans(9)))];
    service.controlerLot.and.returnValue(of([{ index: 0, erreurs: ['refus'], doublon: null }]));
    composant.creer();
    const envoyee = service.controlerLot.calls.mostRecent().args[0][0].demande;
    expect(envoyee.typeCaution).toBe('PROVISOIRE');
    expect(envoyee.marcheId).toBeNull();
    expect(envoyee.dateOuverture).toBe(dans(9));
  });

  it('GBAN-74 : le tableau est trié par ouverture, la plus proche en premier, avec compte à rebours et état', () => {
    const { el, composant } = etape3([
      brouillon(origine(2, dans(10), dans(7))),
      brouillon(origine(3, null, null)),
      brouillon(origine(4, dans(4), dans(2)), { modeDepot: null }),
    ]);
    const lignes = Array.from(el.querySelectorAll('tbody tr'));
    expect(lignes.map(tr => tr.querySelector('.imp-ao strong')?.textContent?.trim())).toEqual(['AO-4/2026', 'AO-2/2026', 'AO-3/2026']);
    expect(lignes[0].textContent).toContain('J-4 · urgent'); // compte à rebours du serveur (GBAN-81)
    expect(lignes[1].textContent).toContain('J-10');
    expect(lignes[1].textContent).not.toContain('urgent');
    expect(lignes[0].textContent).toContain('Mode de dépôt à choisir');
    expect(lignes[1].textContent).toContain('Complète');
    expect(lignes[2].textContent).toContain('Date manquante');
    expect(lignes[2].textContent).toContain('Anomalie à corriger');
    expect(composant.nbCompletes).toBe(1);
    expect(el.textContent).toContain('samedis, dimanches et jours fériés exclus');
  });

  it('GBAN-74 : la date proposée est expliquée ; une date que le délai ne permet plus est signalée urgente', () => {
    const { composant } = etape3([brouillon(origine(2, dans(10), dans(7))), brouillon(origine(4, dans(4), dans(1)))]);
    const [normale, urgente] = composant.lignes;
    expect(composant.noteDate(normale)).toBe('Ouverture − 3 jours ouvrés');
    expect(composant.estUrgente(normale)).toBeFalse();
    expect(composant.estUrgente(urgente)).toBeTrue();
    expect(composant.noteDate(urgente)).toContain('Délai de 3 jours ouvrés impossible');
    normale.dateSouhaitee = dans(8);
    expect(composant.estUrgente(normale)).toBeTrue();
  });

  it('un clic sur une ligne ouvre sa fiche modifiable ; rien ne change avant « Appliquer »', async () => {
    const { fixture, composant, el } = etape3([brouillon(origine(4, dans(10), dans(7)), { villeExecution: '' })]);
    (el.querySelector('tbody tr') as HTMLTableRowElement).click();
    fixture.detectChanges();
    expect(composant.enEdition).toBe(composant.lignes[0]);
    expect(composant.erreursFiche).toContain('La ville d’exécution est obligatoire.');
    expect(document.querySelector('.dc-fiche')?.textContent).toContain('La ville d’exécution est obligatoire.');

    composant.ficheEdition!.villeExecution = 'Meknès';
    composant.ficheEdition!.modeDepot = 'PHYSIQUE';
    expect(composant.lignes[0].villeExecution).toBe('');
    composant.fermerFiche();
    expect(composant.lignes[0].villeExecution).toBe('');

    composant.ouvrirFiche(composant.lignes[0]);
    composant.ficheEdition!.villeExecution = 'Meknès';
    composant.ficheEdition!.modeDepot = 'PHYSIQUE';
    composant.ficheEdition!.modeleCaution = 'STANDARD';
    composant.appliquerFiche();
    fixture.detectChanges();
    expect(composant.lignes[0].villeExecution).toBe('Meknès');
    expect(composant.etat(composant.lignes[0])).toBe('complete');
    await fixture.whenStable(); // laisse la fenêtre finir de se fermer avant la destruction du composant
  });

  it('un clic dans une case de saisie du tableau n’ouvre pas la fiche, et une ligne exclue n’en a pas', () => {
    const { fixture, composant, el } = etape3([brouillon(origine(4, dans(10), dans(7)))]);
    (el.querySelector('tbody tr select') as HTMLSelectElement).click();
    expect(composant.enEdition).toBeNull();
    composant.basculerExclusion(composant.lignes[0]);
    fixture.detectChanges();
    (el.querySelector('tbody tr') as HTMLTableRowElement).click();
    expect(composant.enEdition).toBeNull();
  });

  it('GBAN-74 : changer la date d’ouverture dans la fiche fait reproposer la date souhaitée par le serveur', () => {
    const { composant } = etape3([brouillon(origine(4, dans(4), dans(1)))]);
    composant.ouvrirFiche(composant.lignes[0]);
    composant.ficheEdition!.dateOuverture = dans(10);
    composant.appliquerFiche();
    expect(service.proposerDateSouhaitee).toHaveBeenCalledWith(dans(10));
    expect(composant.lignes[0].dateSouhaitee).toBe(dans(7));
  });

  it('une date souhaitée choisie dans la fiche n’est pas remplacée quand l’ouverture change aussi', () => {
    const { composant } = etape3([brouillon(origine(4, dans(4), dans(1)))]);
    composant.ouvrirFiche(composant.lignes[0]);
    composant.ficheEdition!.dateOuverture = dans(10);
    composant.ficheEdition!.dateSouhaitee = dans(5);
    composant.appliquerFiche();
    expect(composant.lignes[0].dateSouhaitee).toBe(dans(5));
  });

  it('GBAN-74 : « Afficher seulement les lignes à compléter » masque les lignes complètes et explique un tableau vide', () => {
    const { fixture, composant, el } = etape3([brouillon(origine(2, dans(10), dans(7)))]);
    composant.seulementACompleter = true;
    fixture.detectChanges();
    expect(el.querySelector('.imp-vide')?.textContent).toContain('Toutes les lignes sont complètes');
  });
});
