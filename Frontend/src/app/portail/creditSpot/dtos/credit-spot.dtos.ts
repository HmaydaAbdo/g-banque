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
}

/** Un crédit proposé dans la liste de choix : la banque, le plafond et la période suffisent à le reconnaître. */
export interface CreditOption {
  id: number;
  label: string;
  credit: CreditSpotResponseDto;
}
