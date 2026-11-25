export type StatutRemboursementCreditSpot = 'PREVU' | 'PAYE';

export interface RemboursementCreditSpotRequestDto {
  creditSpotId: number;
  libelle: string;
  observation: string;
  montant: number;
  /** yyyy-MM-dd */
  dateEmission: string;
}

/** Critères de la liste : tous les champs sont des filtres ; les dates sont des bornes yyyy-MM-dd incluses. */
export interface RemboursementCreditSpotSearchDto {
  banqueId?: number;
  creditSpotId?: number;
  libelle?: string;
  observation?: string;
  statut?: StatutRemboursementCreditSpot;
  montantMin?: number;
  montantMax?: number;
  dateEmissionDebut?: string;
  dateEmissionFin?: string;
  dateOperationDebut?: string;
  dateOperationFin?: string;
  dateValeurDebut?: string;
  dateValeurFin?: string;
}

export interface RemboursementCreditSpotResponseDto {
  id: number;
  creditSpotId: number;
  banqueId: number;
  banqueNom: string;
  creditPlafond: number;
  creditDateDebut: string;
  creditDateFin: string;
  libelle: string;
  observation: string;
  montant: number;
  dateEmission: string;
  statut: StatutRemboursementCreditSpot;
  dateOperation: string | null;
  dateValeur: string | null;
  /** Agios du remboursement payé (null tant qu'il est prévu). */
  agiosId: number | null;
  /** Montant TTC de l'agios : facturé s'il est rapproché, calculé sinon. */
  agiosTtc: number | null;
  agiosRapproche: boolean | null;
}
