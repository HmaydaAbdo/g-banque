export interface DemandeCautionCreateDto {
  referenceContexte: string;
  nomMarche: string;
  montantMarche: number;
  typeCaution: 'DEFINITIVE' | 'PROVISOIRE' | 'AVANCE' | 'RETENUE_GARANTIE';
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
  /** Déduit du type : provisoire = appel d'offres, autre type = marché acquis. */
  contexte: 'APPEL_OFFRES' | 'MARCHE_ACQUIS';
  statut: 'A_SIGNER_DT' | 'A_SIGNER_DAF' | 'A_RECUPERER_SECRETARIAT';
  /** Document de signature dans lequel la demande figure, une fois imprimée. */
  dossierId: number | null;
  /** Banque retenue par la DAF, saisie par Finance. */
  banqueId: number | null;
  banqueNom: string | null;
  creePar: string;
  createdAt: string;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
  exempleNomFichier: string | null;
  modeDepot: ModeDepot;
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
