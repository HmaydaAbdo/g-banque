import { StatutDemande } from './circuit-demande.dto';

export type TypeCautionDemande = 'DEFINITIVE' | 'PROVISOIRE' | 'AVANCE' | 'RETENUE_GARANTIE' | 'DIVERSE';

/** Nature de la caution, partagée par le formulaire, la liste et la validation DAF. */
export const LIBELLES_TYPE_CAUTION: Record<TypeCautionDemande, string> = {
  PROVISOIRE: 'Provisoire',
  DEFINITIVE: 'Définitive',
  AVANCE: 'Restitution d’avance',
  RETENUE_GARANTIE: 'Retenue de garantie',
  DIVERSE: 'Diverse',
};

export interface DemandeCautionCreateDto {
  referenceContexte: string;
  nomMarche: string;
  /** Montant du marché ou budget de l'appel d'offres ; null pour une caution diverse (fournisseur). */
  montantMarche: number | null;
  /** Fournisseur d'une caution diverse, saisi en texte libre ; null pour toute autre caution. */
  fournisseur: string | null;
  typeCaution: TypeCautionDemande;
  montantCaution: number;
  maitreOuvrage: string;
  dateSouhaitee: string;
  villeExecution: string;
  /** Date d'ouverture de l'appel d'offres (limite des candidatures) ; null pour un marché acquis. */
  dateOuverture: string | null;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
  /** Électronique : Marchés dépose sur le portail des marchés publics ; physique : le coursier dépose à la banque. */
  modeDepot: ModeDepot;
}

export type ModeDepot = 'ELECTRONIQUE' | 'PHYSIQUE';

/** Libellés du mode de dépôt, partagés par le formulaire, la liste et l'import. */
export const LIBELLES_MODE_DEPOT: Record<ModeDepot, string> = {
  ELECTRONIQUE: 'Électronique (portail)',
  PHYSIQUE: 'Physique (banque)',
};

/** Options proposées à la saisie, avec l'explication de chaque mode. */
export const OPTIONS_MODE_DEPOT: { value: ModeDepot; label: string; aide: string }[] = [
  { value: 'ELECTRONIQUE', label: 'Dépôt électronique', aide: 'Marchés dépose la demande sur le portail des marchés publics.' },
  { value: 'PHYSIQUE', label: 'Dépôt physique', aide: 'Le coursier dépose la demande papier à la banque.' },
];

export interface DemandeCautionResponseDto extends DemandeCautionCreateDto {
  id: number;
  /** Compte à rebours avant l'ouverture (GBAN-81) ; absent sans date d'ouverture. */
  compteARebours: CompteARebours | null;
  /** Déduit du type : provisoire = appel d'offres, diverse = fournisseur, autre type = marché acquis. */
  contexte: 'APPEL_OFFRES' | 'MARCHE_ACQUIS' | 'FOURNISSEUR';
  statut: StatutDemande;
  /** Banque choisie par la DAF lors de sa validation. */
  banqueId: number | null;
  banqueNom: string | null;
  creePar: string;
  createdAt: string;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
  exempleNomFichier: string | null;
  modeDepot: ModeDepot;
  validationDtPar: string | null;
  validationDtLe: string | null;
  validationDafPar: string | null;
  validationDafLe: string | null;
  refusPar: string | null;
  refusLe: string | null;
  motifRefus: string | null;
  /**
   * La banque choisie exige une demande remplie à la main et la demande est à modèle standard (GBAN-96) : formulaire
   * vierge imprimé, rempli, signé, scanné puis joint ; le courrier envoie ce scan à la place du modèle.
   */
  demandeManuscrite: boolean;
  demandeSigneeNomFichier: string | null;
  demandeSigneePar: string | null;
  /** Marchés, Finance ou Administration. */
  demandeSigneeDepartement: string | null;
  demandeSigneeLe: string | null;
  /** Le courrier à la banque est parti : le scan est figé. */
  courrierEnvoye: boolean;
}

/**
 * Compte à rebours avant l'ouverture (GBAN-81), calculé par le serveur : jours calendaires restants (négatif une fois
 * l'ouverture passée) et urgence (N jours ouvrés ou moins avant l'ouverture = urgente).
 */
export interface CompteARebours {
  jours: number;
  urgence: 'DANS_LES_DELAIS' | 'URGENTE' | 'DEPASSEE';
}

/** Date souhaitée de réception proposée par le serveur pour une date d'ouverture (GBAN-80). */
export interface DateSouhaiteeProposee {
  dateSouhaitee: string;
  /** Vrai quand le délai en jours ouvrés ne peut plus être respecté. */
  urgente: boolean;
  delaiJoursOuvres: number;
  compteARebours: CompteARebours;
}
