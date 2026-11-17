import {Status} from "../../prefinancements/enums/Status";
import { TypeAgios } from '../../agios-calcul/enums/TypeAgios';

export type NatureEcartAgios = 'RECLAMATION' | 'BENEFIQUE' | 'AUCUN_ECART';

export interface AgiosResponseDto {
  id: number;
  libelle: string;
  observation: string;
  montant: number;
  banqueId: number;
  banqueNom: string;
  dateEmission: string;
  dateValeur: string;
  dateOperation: string;
  status: Status;
  typeAgios: TypeAgios | null;
  periodicite: 'TRIMESTRIEL' | 'MENSUEL' | 'PAR_LCN' | 'PAR_REMBOURSEMENT' | null;
  periodeNumero: number | null;
  annee: number | null;
  montantFacture: number | null;
  montantCalcule: number | null;
  montantCalculeHt: number | null;
  lcnId: number | null;
  prefinancementId: number | null;
  /** Agios créé et calculé pour une opération précise (LCN ou remboursement) : sa modification passe par cette opération. */
  individuel: boolean;
  tauxAnnuel: number | null;
  tauxTvaCalcul: number | null;
  /** Facturé moins calculé, en DH, calculé à la lecture et jamais stocké. */
  ecart: number | null;
  natureEcart: NatureEcartAgios | null;
}
