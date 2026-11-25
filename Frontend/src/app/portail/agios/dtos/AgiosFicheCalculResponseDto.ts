/**
 * Fiche de calcul d'un agios sur LCN, sur remboursement de préfinancement ou de crédit spot : période couverte et éléments de
 * la formule. Pour un remboursement de crédit spot, `parts` détaille les déblocages remboursés (la période et les jours sont
 * ceux de la part la plus ancienne) ; vide sinon.
 */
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
  parts: AgiosFichePartDto[];
}

/** Part d'un déblocage de crédit spot remboursée : sa date de valeur, le montant consommé et ses jours d'intérêts. */
export interface AgiosFichePartDto {
  dateValeurDeblocage: string;
  montant: number;
  jours: number;
}
