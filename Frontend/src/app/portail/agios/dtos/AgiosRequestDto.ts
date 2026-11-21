

export interface AgiosRequestDto {
  /** Montant TTC facturé par la banque (saisie manuelle). */
  montantFacture: number;
  banqueId: number;
  dateEmission: string;
  libelle?: string;
  observation?: string;
}
