import { TypeAgios } from '../enums/TypeAgios';
import { AgiosResponseDto } from './AgiosResponseDto';

/** Groupe d'agios de marché fusionnables : agios à payer d'une même banque, d'un même type et d'une même période. */
export interface AgiosFusionCandidatDto {
  banqueId: number;
  banqueNom: string;
  typeAgios: TypeAgios;
  periodicite: string;
  periodeNumero: number;
  annee: number;
  /** Somme des calculés des agios du groupe. */
  totalCalcule: number;
  /** Agios de marché du groupe, par numéro de marché. */
  agios: AgiosResponseDto[];
}
