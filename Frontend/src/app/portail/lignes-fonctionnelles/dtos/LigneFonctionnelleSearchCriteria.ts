// LigneFonctionnelleSearchCriteria.ts

export interface LigneFonctionnelleSearchCriteria {
  banqueId?: number;
  natureLigneFonctionnelleId?: number;
  yearDepart?: number;
  marcheId?: number | null;
  actif: boolean;
  isExpired?: boolean;
  /** Vrai : seuls les mouvements payés comptent (Préfinancement, Droit Constaté, Factoring) ; faux : payés + prévus. */
  payeSeulement?: boolean;
}
