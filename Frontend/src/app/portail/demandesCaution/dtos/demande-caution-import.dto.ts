import { DemandeCautionCreateDto } from './demande-caution-create.dto';

export interface AnomalieImport {
  /** Propriété de la ligne concernée (ex. « villeExecution »). */
  champ: string;
  message: string;
  /** Une anomalie bloquante doit être corrigée avant de créer la demande ; sinon, simple avertissement. */
  bloquante: boolean;
}

export interface DemandeExistante {
  id: number;
  reference: string;
  objet: string;
  typeCaution: DemandeCautionCreateDto['typeCaution'];
  montantCaution: number;
  dateSouhaitee: string;
  statut: string;
  creePar: string;
}

export interface CautionExistante {
  id: number;
  numeroCaution: string;
  banqueNom: string;
  montant: number;
  dateDePrise: string;
  active: boolean;
}

/** Ce qui existe déjà pour la référence d'une ligne : l'utilisateur décide de la garder ou de l'exclure. */
export interface DoublonImport {
  demandes: DemandeExistante[];
  cautions: CautionExistante[];
  /** Numéros (dans la feuille Excel) des autres lignes portant la même référence. */
  autresLignes: number[];
}

export interface LigneImport {
  /** Numéro de la ligne dans la feuille Excel. */
  ligne: number;
  numeroAppelOffres: string;
  objet: string;
  budget: number | null;
  villeExecution: string;
  dateOuverture: string | null;
  maitreOuvrage: string;
  montantDemande: number | null;
  dateSouhaitee: string | null;
  anomalies: AnomalieImport[];
  corrections: string[];
  doublon: DoublonImport | null;
}

export interface CorrespondanceColonneImport {
  position: number;
  champ: string;
  enteteFichier: string;
}

export interface ResultatAnalyseImport {
  lignes: LigneImport[];
  correspondances: CorrespondanceColonneImport[];
  lignesExemplesIgnorees: number;
}

export interface ControleLigne {
  index: number;
  erreurs: string[];
  doublon: DoublonImport | null;
}

export interface LigneLot {
  demande: DemandeCautionCreateDto;
  exempleJoint: boolean;
}

export type TypeCaution = DemandeCautionCreateDto['typeCaution'];
export type ModeleCaution = DemandeCautionCreateDto['modeleCaution'];
export type DecisionDoublon = 'garder' | 'exclure';

/**
 * Ligne en cours de préparation dans l'assistant d'import : les données du fichier, complétées par les choix de
 * l'utilisateur (nature, marché, modèle, exemple joint) et sa décision sur un éventuel doublon.
 */
export interface LigneBrouillon {
  origine: LigneImport;
  exclue: boolean;
  /** Décision de l'utilisateur sur un doublon ; null tant qu'il n'a pas tranché. */
  decisionDoublon: DecisionDoublon | null;
  /** Référence sur laquelle porte la décision : si elle change ensuite (choix d'un marché), il faut trancher de nouveau. */
  referenceDecidee: string | null;
  typeCaution: TypeCaution | null;
  marcheId: number | null;
  referenceContexte: string;
  nomMarche: string;
  montantMarche: number | null;
  villeExecution: string;
  dateOuverture: string | null;
  maitreOuvrage: string;
  montantCaution: number | null;
  dateSouhaitee: string | null;
  modeleCaution: ModeleCaution | null;
  exemple: File | null;
}
