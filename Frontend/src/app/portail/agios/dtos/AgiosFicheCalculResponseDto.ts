/** Fiche de calcul d'un agios sur LCN ou sur remboursement de préfinancement : période couverte et éléments de la formule. */
export interface AgiosFicheCalculResponseDto {
  periodicite: 'PAR_LCN' | 'PAR_REMBOURSEMENT';
  origine: string;
  /** Premier jour compté (inclus), `yyyy-MM-dd`. */
  debut: string;
  /** Dernier jour compté (inclus), `yyyy-MM-dd`. */
  fin: string;
  jours: number;
  base: number;
  tauxAnnuel: number;
  tauxTva: number;
  interetsHt: number;
  tva: number;
  totalTtc: number;
}
