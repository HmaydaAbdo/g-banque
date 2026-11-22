/** Saisie d'un complément d'agios : la banque, le type et la période sont repris de l'agios principal. */
export interface AgiosComplementRequestDto {
  libelle: string;
  observation: string;
  /** Montant TTC facturé par la banque pour ce complément. */
  montantFacture: number;
  /** Date d'émission au format `yyyy-MM-dd`. */
  dateEmission: string;
}
