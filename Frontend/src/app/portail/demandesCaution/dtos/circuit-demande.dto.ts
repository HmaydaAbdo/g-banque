/**
 * Circuit sans papier d'une demande de caution (GBAN-76, GBAN-77) : la Direction technique valide ou refuse, puis la
 * Direction financière choisit la banque et valide ou refuse ; l'état final dépend du mode de dépôt.
 */
export type StatutDemande = 'A_VALIDER_DT' | 'A_VALIDER_DAF' | 'A_RECUPERER_SECRETARIAT' | 'A_DEPOSER_PORTAIL' | 'REFUSEE';

export interface EnvoiEmailBanque {
  id: number;
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  destinataires: string;
  copies: string | null;
  objet: string;
  envoyePar: string;
  envoyeLe: string;
}

export interface AffectationBanque {
  demandeId: number;
  banqueId: number | null;
}

/** Situation de la ligne de caution consommée par une demande chez la banque choisie. */
export interface DisponibiliteLigne {
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  ligneTrouvee: boolean;
  typeLigne: 'GENERALE' | 'SPECIFIQUE' | null;
  natureLibelle: string;
  plafond: number | null;
  encoursActuel: number | null;
  disponibleAvant: number | null;
  montantDemande: number;
  disponibleApres: number | null;
  depassement: boolean;
  message: string | null;
}

/** Courrier à la banque d'une demande validée par la DAF : seul le modèle est joint, jamais le document interne. */
export interface ApercuCourrier {
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  objet: string;
  corpsHtml: string;
  piecesJointes: string[];
  dejaEnvoye: boolean;
  /** Adresses de la fiche de la banque. */
  destinatairesSuggeres: string;
  /** Adresses mises en copie par défaut (paramétrage du serveur). */
  copiesSuggerees: string;
  /** Courriers déjà envoyés pour cette demande, du plus récent au plus ancien. */
  envois: EnvoiEmailBanque[];
}

/** Libellés des états du circuit, partagés par la liste, le Kanban et les indicateurs. */
export const LIBELLES_STATUT: Record<StatutDemande, string> = {
  A_VALIDER_DT: 'À valider DT',
  A_VALIDER_DAF: 'À valider DAF',
  A_RECUPERER_SECRETARIAT: 'À récupérer par secrétariat',
  A_DEPOSER_PORTAIL: 'À déposer sur le portail',
  REFUSEE: 'Refusée',
};

export const STATUTS_DU_CIRCUIT: StatutDemande[] = ['A_VALIDER_DT', 'A_VALIDER_DAF', 'A_RECUPERER_SECRETARIAT', 'A_DEPOSER_PORTAIL', 'REFUSEE'];

/** Ce qui reste à faire dans chaque état, partagé par le Kanban et les indicateurs des tableaux de bord. */
export const AIDES_STATUT: Record<StatutDemande, string> = {
  A_VALIDER_DT: 'Demande enregistrée : la Direction technique la valide ou la refuse dans G-Banque',
  A_VALIDER_DAF: 'Validée par la DT : la DAF choisit la banque, puis valide ou refuse',
  A_RECUPERER_SECRETARIAT: 'Validée par la DAF, dépôt physique : le secrétariat remet la demande au coursier',
  A_DEPOSER_PORTAIL: 'Validée par la DAF, dépôt électronique : Marchés la dépose sur le portail des marchés publics',
  REFUSEE: 'Refusée par la DT ou la DAF, avec un motif : état définitif',
};

/** Validée par la DAF : le courrier à la banque peut être préparé. */
export const STATUTS_APRES_DAF: StatutDemande[] = ['A_RECUPERER_SECRETARIAT', 'A_DEPOSER_PORTAIL'];

/** Couleur de l'étiquette d'état. */
export const SEVERITES_STATUT: Record<StatutDemande, 'warning' | 'info' | 'success' | 'danger'> = {
  A_VALIDER_DT: 'warning',
  A_VALIDER_DAF: 'info',
  A_RECUPERER_SECRETARIAT: 'success',
  A_DEPOSER_PORTAIL: 'success',
  REFUSEE: 'danger',
};

/** Nombre maximal de demandes imprimées ou validées en une seule fois (même limite que le serveur). */
export const MAX_DEMANDES_PAR_LOT = 50;
