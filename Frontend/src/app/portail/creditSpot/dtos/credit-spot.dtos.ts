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
