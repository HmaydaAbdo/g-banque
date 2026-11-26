import { DemandeCautionCreateDto, ModeDepot } from './demande-caution-create.dto';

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

export interface ResultatAnalyseImport {
  lignes: LigneImport[];
  lignesExemplesIgnorees: number;
  /** Délai en jours ouvrés avant l'ouverture, en vigueur au moment de l'analyse (GBAN-80). */
  delaiJoursOuvres: number;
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

export type ModeleCaution = DemandeCautionCreateDto['modeleCaution'];
export type DecisionDoublon = 'garder' | 'exclure';

/**
 * Ligne en cours de préparation dans l'assistant d'import : les données du fichier, complétées par les choix de
 * l'utilisateur (modèle, mode de dépôt, exemple joint) et sa décision sur un éventuel doublon. L'import ne crée que
 * des cautions provisoires (GBAN-74) : la nature n'est pas choisie.
 */
export interface LigneBrouillon {
  origine: LigneImport;
  exclue: boolean;
  /** Décision de l'utilisateur sur un doublon ; null tant qu'il n'a pas tranché. */
  decisionDoublon: DecisionDoublon | null;
  /** Référence sur laquelle porte la décision : si elle change ensuite (correction du numéro), il faut trancher de nouveau. */
  referenceDecidee: string | null;
  referenceContexte: string;
  nomMarche: string;
  montantMarche: number | null;
  villeExecution: string;
  dateOuverture: string | null;
  maitreOuvrage: string;
  montantCaution: number | null;
  dateSouhaitee: string | null;
  modeleCaution: ModeleCaution | null;
  /** Mode de dépôt choisi pour cette ligne ; aucun par défaut. */
  modeDepot: ModeDepot | null;
  exemple: File | null;
}
