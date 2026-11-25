import { Decimal } from 'decimal.js';

export interface MarcheResponseDTO {
  id: number;
  numero: string;
  nom: string;
  montant: number;
  maitreDouvrage: string;
  dateDebutDesTravaux?: string;
  dateDAchievementDesTravaux?: string;
  banqueNom:string;
  banqueId:number;
  actif: boolean;
  createdAt: Date;
  modifiedAt: Date;
  /** Dépassement total des remboursements sur les déblocages du marché (GBAN-40), calculé à l'affichage ; absent = aucun. */
  depassement?: number | null;
}
