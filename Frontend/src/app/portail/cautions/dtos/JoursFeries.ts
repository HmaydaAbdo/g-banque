/** Jours fériés du domaine Caution (GBAN-82) : exclus des jours ouvrés comme les samedis et dimanches. */
export type TypeFeteFeriee = 'CIVILE' | 'RELIGIEUSE';

/** Automatique : fête civile à date fixe ; Estimée / Confirmée : fête religieuse ; Ajouté : jour ponctuel. */
export type StatutJourFerie = 'AUTOMATIQUE' | 'ESTIMEE' | 'CONFIRMEE' | 'AJOUTE';

export interface JourFerie {
  /** Date du jour férié (aaaa-mm-jj). */
  date: string;
  libelle: string;
  type: TypeFeteFeriee | null;
  statut: StatutJourFerie;
  /** Fête d'origine, absente pour un jour ajouté. */
  feteId: number | null;
  /** Année de l'hégire, pour une fête religieuse. */
  anneeHegire: number | null;
  /** Premier jour de la fête (estimé ou confirmé). */
  premierJour: string | null;
  /** Premier jour d'après le calendrier hégirien, avant toute confirmation. */
  premierJourEstime: string | null;
  nombreJours: number | null;
  /** Jour ajouté par l'administrateur, à retirer par cet identifiant. */
  ponctuelId: number | null;
}

export interface FeteFeriee {
  id: number;
  libelle: string;
  type: TypeFeteFeriee;
  /** « 30 juillet » ou « 1er Chawwal ». */
  repere: string;
  nombreJours: number;
  active: boolean;
}

export interface CalendrierJoursFeries {
  annee: number;
  jours: JourFerie[];
  fetes: FeteFeriee[];
}

export interface ConfirmationFeteRequest {
  feteId: number;
  anneeHegire: number;
  premierJour: string;
}

export interface JourFeriePonctuelRequest {
  date: string;
  libelle: string;
}

export interface ReglageFeteRequest {
  id: number;
  active: boolean;
  nombreJours: number;
}

/** Date souhaitée d'une demande « À signer DT » qui change avec la modification. */
export interface ChangementDateSouhaitee {
  demandeId: number;
  referenceContexte: string;
  dateOuverture: string;
  ancienneDate: string;
  nouvelleDate: string;
}

export interface ImpactJoursFeries {
  /** Faux pour un aperçu : rien n'a été enregistré. */
  enregistre: boolean;
  changements: ChangementDateSouhaitee[];
}
