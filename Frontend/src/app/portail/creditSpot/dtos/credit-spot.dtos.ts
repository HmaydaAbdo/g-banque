export type StatutCreditSpot = 'ACTIF' | 'ARCHIVE';

export interface CreditSpotRequestDto {
  banqueId: number;
  plafond: number;
  tauxAnnuel: number;
  /** yyyy-MM-dd */
  dateDebut: string;
  /** yyyy-MM-dd */
  dateFin: string;
}

export interface CreditSpotSearchDto {
  banqueId?: number;
  statut?: StatutCreditSpot;
}

export interface CreditSpotResponseDto {
  id: number;
  banqueId: number;
  banqueNom: string;
  plafond: number;
  tauxAnnuel: number;
  dateDebut: string;
  dateFin: string;
  statut: StatutCreditSpot;
  /** Déblocages − remboursements comptés à la date consultée (calculé, jamais stocké). */
  encours: number;
  /** Plafond − encours ; négatif en cas de dépassement. */
  disponible: number;
}

/** Déblocage ou remboursement compté dans l'encours à la date consultée. */
export interface MouvementEncoursCreditSpotDto {
  nature: 'DEBLOCAGE' | 'REMBOURSEMENT';
  id: number;
  libelle: string;
  montant: number;
  statut: 'PREVU' | 'PAYE';
  dateEmission: string;
  dateValeur: string | null;
  /** Date à partir de laquelle il compte : valeur s'il est payé, émission sinon. */
  dateComptee: string;
}

/** Détail de l'encours d'un crédit à une date. */
export interface CreditSpotEncoursResponseDto {
  credit: CreditSpotResponseDto;
  dateReference: string;
  payeSeulement: boolean;
  mouvements: MouvementEncoursCreditSpotDto[];
}

/** Date de consultation (yyyy-MM-dd, aujourd'hui si absente) et vue des opérations. */
export interface ConsultationEncours {
  dateReference?: string | null;
  payeSeulement: boolean;
}

/** Ce qui identifie un crédit dans une liste de choix : sans l'encours, propre à une date de consultation. */
export type CreditSpotIdentite = Omit<CreditSpotResponseDto, 'encours' | 'disponible'>;

/** Un crédit proposé dans la liste de choix : la banque, le plafond et la période suffisent à le reconnaître. */
export interface CreditOption {
  id: number;
  label: string;
  credit: CreditSpotIdentite;
}
