export type StatutDeblocageCreditSpot = 'PREVU' | 'PAYE';

export interface DeblocageCreditSpotRequestDto {
  creditSpotId: number;
  libelle: string;
  observation: string;
  montant: number;
  /** yyyy-MM-dd */
  dateEmission: string;
  /** yyyy-MM-dd */
  dateEcheance: string;
}

/** Critères de la liste : tous les champs sont des filtres ; les dates sont des bornes yyyy-MM-dd incluses. */
export interface DeblocageCreditSpotSearchDto {
  banqueId?: number;
  creditSpotId?: number;
  libelle?: string;
  observation?: string;
  statut?: StatutDeblocageCreditSpot;
  montantMin?: number;
  montantMax?: number;
  dateEmissionDebut?: string;
  dateEmissionFin?: string;
  dateEcheanceDebut?: string;
  dateEcheanceFin?: string;
  dateOperationDebut?: string;
  dateOperationFin?: string;
  dateValeurDebut?: string;
  dateValeurFin?: string;
}

export interface DeblocageCreditSpotResponseDto {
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
  dateEcheance: string;
  statut: StatutDeblocageCreditSpot;
  dateOperation: string | null;
  dateValeur: string | null;
}
