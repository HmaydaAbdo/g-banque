import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { LigneImport } from '../../dtos/demande-caution-import.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { DemandeCautionImportComponent } from './demande-caution-import.component';

const origine: LigneImport = {
  ligne: 5, numeroAppelOffres: 'AO-12/2026', objet: 'Travaux', budget: 1000000, villeExecution: 'Rabat',
  dateOuverture: new Date(Date.now() + 9 * 86400000).toISOString().slice(0, 10), maitreOuvrage: 'DPETL',
  montantDemande: 20000, dateSouhaitee: new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10),
  anomalies: [], corrections: [], doublon: null,
};

describe('DemandeCautionImportComponent — mode de dépôt ligne par ligne (GBAN-73)', () => {
  let composant: DemandeCautionImportComponent;

  beforeEach(() => {
    try { sessionStorage.clear(); } catch { /* stockage indisponible */ }
    TestBed.configureTestingModule({
      imports: [DemandeCautionImportComponent],
      providers: [provideRouter([]), { provide: DemandeCautionService, useValue: {} }, { provide: DossierSignatureService, useValue: {} }],
    });
    composant = TestBed.createComponent(DemandeCautionImportComponent).componentInstance;
  });

  const ligneComplete = () => ({
    origine, exclue: false, decisionDoublon: 'garder' as const, referenceDecidee: null, typeCaution: 'PROVISOIRE' as const,
    marcheId: null, referenceContexte: origine.numeroAppelOffres, nomMarche: origine.objet, montantMarche: origine.budget,
    villeExecution: origine.villeExecution, dateOuverture: origine.dateOuverture, maitreOuvrage: origine.maitreOuvrage,
    montantCaution: origine.montantDemande, dateSouhaitee: origine.dateSouhaitee, modeleCaution: 'STANDARD' as const,
    modeDepot: null, exemple: null,
  });

  it('une ligne sans mode de dépôt reste incomplète : aucun mode n’est proposé par défaut', () => {
    const ligne = ligneComplete();
    expect(composant.erreursLigne(ligne)).toEqual(['Choisissez le mode de dépôt (électronique ou physique).']);
  });

  it('une fois le mode choisi, la ligne est complète et le récapitulatif le nomme', () => {
    const ligne = { ...ligneComplete(), modeDepot: 'ELECTRONIQUE' as const };
    expect(composant.erreursLigne(ligne)).toEqual([]);
    expect(composant.libelleDepot(ligne.modeDepot)).toBe('Électronique (portail)');
    expect(composant.libelleDepot(null)).toBe('Mode à choisir');
  });
});
