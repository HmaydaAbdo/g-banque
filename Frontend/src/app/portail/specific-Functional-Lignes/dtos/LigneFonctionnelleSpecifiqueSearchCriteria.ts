
export interface LigneFonctionnelleSpecifiqueSearchCriteria   {
  banqueId?: number;
  natureLigneFonctionnelleId?: number;
  yearDepart?: number;
  actif: boolean;
  isExpired?: boolean;
  marcheId?: number;
  /** Vrai : seuls les mouvements payés comptent (Préfinancement, Droit Constaté, Factoring) ; faux : payés + prévus. */
  payeSeulement?: boolean;
}
