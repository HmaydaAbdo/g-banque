/**
 * Réglages du courrier des demandes de caution d'une banque : adresses e-mail (null : aucune adresse) et exigence d'une
 * demande remplie à la main puis scannée (GBAN-96).
 */
export interface EmailsCourrierBanque {
  banqueId: number;
  nom: string;
  emailsCourrier: string | null;
  demandeManuscrite: boolean;
}
