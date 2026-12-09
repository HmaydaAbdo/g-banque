import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { FicheDemande, FicheDemandeComponent } from './fiche-demande.component';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';

const FICHE: FicheDemande = {
  referenceContexte: 'AO 12', nomMarche: 'Objet', maitreOuvrage: 'DPETL', villeExecution: 'Meknès', montantMarche: 100, montantCaution: 10,
  dateOuverture: null, dateSouhaitee: '2026-12-20', modeleCaution: 'STANDARD', modeDepot: 'PHYSIQUE', typeCaution: 'PROVISOIRE',
};

const demande = (extra: Partial<DemandeCautionResponseDto> = {}) => ({
  id: 12, statut: 'A_RECUPERER_SECRETARIAT', banqueNom: 'CIH', creePar: 'agent', createdAt: '2026-12-01T09:00:00Z',
  validationDtPar: 'dt', validationDtLe: '2026-12-02T09:00:00Z', validationDafPar: 'daf', validationDafLe: '2026-12-03T09:00:00Z',
  demandeManuscrite: true, demandeSigneeNomFichier: null, demandeSigneePar: null, demandeSigneeDepartement: null, demandeSigneeLe: null,
  courrierEnvoye: false, ...extra,
}) as unknown as DemandeCautionResponseDto;

describe('FicheDemandeComponent — demande remplie à la main (GBAN-96)', () => {
  let fixtureCourante: ReturnType<typeof TestBed.createComponent<FicheDemandeComponent>> | null = null;
  const ouvrir = (d: DemandeCautionResponseDto) => {
    nettoyer();
    TestBed.configureTestingModule({ imports: [FicheDemandeComponent, NoopAnimationsModule] });
    const fixture = TestBed.createComponent(FicheDemandeComponent);
    fixtureCourante = fixture;
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('fiche', FICHE);
    fixture.componentRef.setInput('demande', d);
    fixture.detectChanges();
    return fixture;
  };
  /** La fiche est ajoutée à <body> : on la lit là, et on la retire entre deux tests pour ne jamais lire celle d'un autre. */
  const corps = () => document.body;
  const nettoyer = () => {
    if (fixtureCourante) {
      fixtureCourante.componentRef.setInput('visible', false);
      fixtureCourante.detectChanges();
      fixtureCourante.destroy();
    }
    fixtureCourante = null;
    TestBed.resetTestingModule();
    document.querySelectorAll('.p-dialog-mask, .p-dialog, .p-component-overlay, .dc-fiche').forEach(n => n.remove());
    document.body.classList.remove('p-overflow-hidden');
  };
  const bouton = (texte: string) => Array.from(corps().querySelectorAll('.dc-fiche-manuscrite button, .dc-fiche-manuscrite label.dc-bouton'))
    .find(b => (b.textContent ?? '').includes(texte)) as HTMLElement | undefined;

  afterEach(nettoyer);

  it('sans scan : formulaire vierge et fiche de remplissage à imprimer, scan à joindre, courrier annoncé bloqué', () => {
    const fixture = ouvrir(demande());
    const c = fixture.componentInstance;
    const evenements: string[] = [];
    c.formulaireVierge.subscribe(() => evenements.push('vierge'));
    c.imprimer.subscribe(() => evenements.push('fiche'));

    expect(corps().querySelector('.dc-fiche-manuscrite h3')?.textContent).toContain('Demande CIH à remplir à la main');
    expect(corps().querySelector('.dc-fiche-manuscrite')?.textContent).toContain('Aucune demande signée jointe');
    bouton('Formulaire vierge')!.click();
    bouton('Fiche de remplissage')!.click();
    expect(evenements).toEqual(['vierge', 'fiche']);
    expect(bouton('Joindre la demande signée')).toBeDefined();
    expect(bouton('Retirer')).toBeUndefined();
  });

  it('le fichier choisi est transmis au parent', () => {
    const fixture = ouvrir(demande());
    const recus: File[] = [];
    fixture.componentInstance.joindreSignee.subscribe(f => recus.push(f));
    const fichier = new File(['%PDF-'], 'scan.pdf', { type: 'application/pdf' });
    const champ = corps().querySelector('.dc-fiche-manuscrite input[type=file]') as HTMLInputElement;
    const transfert = new DataTransfer();
    transfert.items.add(fichier);
    champ.files = transfert.files;
    champ.dispatchEvent(new Event('change'));
    expect(recus).toEqual([fichier]);
  });

  it('avec scan : auteur, département et date affichés ; remplacer et retirer proposés jusqu’à l’envoi du courrier', () => {
    const jointe = { demandeSigneeNomFichier: 'scan.pdf', demandeSigneePar: 'agent', demandeSigneeDepartement: 'Marchés', demandeSigneeLe: '2026-12-09T10:00:00Z' };
    const fixture = ouvrir(demande(jointe));
    const texte = corps().querySelector('.dc-fiche-manuscrite')!.textContent!;
    expect(texte).toContain('scan.pdf');
    expect(texte).toContain('agent (Marchés)');
    expect(bouton('Télécharger')).toBeDefined();
    expect(bouton('Remplacer')).toBeDefined();
    expect(bouton('Retirer')).toBeDefined();
    let retire = false;
    fixture.componentInstance.retirerSignee.subscribe(() => retire = true);
    bouton('Retirer')!.click();
    expect(retire).toBeTrue();
  });

  it('courrier parti : le scan est figé, seul le téléchargement reste', () => {
    ouvrir(demande({ demandeSigneeNomFichier: 'scan.pdf', demandeSigneePar: 'finance', demandeSigneeDepartement: 'Finance', demandeSigneeLe: '2026-12-09T10:00:00Z', courrierEnvoye: true }));
    expect(bouton('Télécharger')).toBeDefined();
    expect(bouton('Remplacer')).toBeUndefined();
    expect(bouton('Retirer')).toBeUndefined();
    expect(corps().querySelector('.dc-fiche-manuscrite')!.textContent).toContain('ne peut plus être modifiée');
  });

  it('banque sans le réglage ou modèle spécifique : aucun bloc', () => {
    ouvrir(demande({ demandeManuscrite: false }));
    expect(corps().querySelector('.dc-fiche-manuscrite')).toBeNull();
  });
});
