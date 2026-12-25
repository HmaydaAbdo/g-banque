/** Années consultées, bornes comprises ; identiques pour une seule année. */
export interface PeriodeEndettement {
  anneeDebut: number;
  anneeFin: number;
}

/** Une ligne du tableau (cumul, mois ou total), montants en DH TTC. */
export interface LigneEndettement {
  libelle: string;
  prelevement: number;
  investissement: number;
  /** Absent sur la ligne de total. */
  endettement: number | null;
}

export interface EndettementLeasing {
  /** Position au 31/12 de l'année précédant la période. */
  cumul: LigneEndettement;
  mois: LigneEndettement[];
  total: LigneEndettement;
}
