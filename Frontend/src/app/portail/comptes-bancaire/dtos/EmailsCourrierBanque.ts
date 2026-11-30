/** Adresses e-mail du courrier des demandes de caution d'une banque ; null : aucune adresse. */
export interface EmailsCourrierBanque {
  banqueId: number;
  nom: string;
  emailsCourrier: string | null;
}
