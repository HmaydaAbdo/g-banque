/** Caution comptée dans l'encours d'une ligne de caution à la date de consultation. */
export interface CautionDeLigneDto {
  id: number;
  numeroCaution: string;
  marcheNumero: string | null;
  designation: string | null;
  montant: number;
  dateDePrise: string;
  dateDeMainLevee: string | null;
}

/** Détail d'une ligne de caution (générale ou spécifique) à une date : plafond, encours, disponible et cautions. */
export interface LigneCautionsResponse {
  dateReference: string;
  banqueNom: string;
  natureLabel: string;
  /** Renseigné pour une ligne spécifique uniquement. */
  marcheNumero: string | null;
  plafond: number;
  encours: number;
  solde: number;
  cautions: CautionDeLigneDto[];
}
