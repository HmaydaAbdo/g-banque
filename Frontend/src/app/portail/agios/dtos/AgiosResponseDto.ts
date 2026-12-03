import {Status} from "../../prefinancements/enums/Status";
import { TypeAgios } from '../enums/TypeAgios';

export type NatureEcartAgios = 'RECLAMATION' | 'BENEFIQUE' | 'AUCUN_ECART';

export interface AgiosResponseDto {
  id: number;
  libelle: string;
  observation: string;
  banqueId: number;
  banqueNom: string;
  /** Marché de l'agios (préfinancement trimestriel, droits constatés, factoring) ; null pour les autres types. */
  marcheId: number | null;
  marcheNumero: string | null;
  /** Fusion d'agios de marché payés ensemble par une seule transaction (GBAN-93). */
  groupe: boolean;
  /** Fusion à laquelle cet agios de marché appartient ; null s'il n'est pas fusionné. */
  agiosGroupeId: number | null;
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
  remboursementCreditSpotId: number | null;
  /** Agios créé et calculé pour une opération précise (LCN ou remboursement) : sa modification passe par cette opération. */
  individuel: boolean;
  /** Agios principal dont cette ligne est un complément (débit supplémentaire de la banque) ; null pour un agios principal. */
  agiosPrincipalId: number | null;
  /** Somme des facturés des compléments rattachés à cet agios principal ; null s'il n'en a pas. */
  montantComplements: number | null;
  tauxAnnuel: number | null;
  tauxTvaCalcul: number | null;
  /** Facturé (compléments inclus) moins calculé, en DH, calculé à la lecture et jamais stocké. */
  ecart: number | null;
  natureEcart: NatureEcartAgios | null;
}
