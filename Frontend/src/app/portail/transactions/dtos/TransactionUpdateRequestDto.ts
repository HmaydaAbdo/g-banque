/**
 * Requête de modification d'une transaction — la transaction est la source de vérité d'une opération payée :
 * ses modifications se propagent à la source (chèque, LCN, agios, etc.). Même politique TVA (taux OU montant)
 * que le dialogue de validation générique (architecture.md, Règle 2). La banque de prélèvement n'est pas éditable.
 */
export interface TransactionUpdateRequestDto {
  dateValeur: string;
  dateOperation: string;
  libelle: string;
  observation: string;
  /** Taux de TVA (%), exclusif de montantTva. */
  tauxTva: number | null;
  /** Montant de TVA en saisie libre, exclusif de tauxTva. */
  montantTva: number | null;
  /** Taux de TVA (%) du calcul théorique d'un agios d'escompte LCN, requis si sa TVA est modifiée en montant. */
  tauxTvaCalcul?: number | null;
  /** Nouveau montant TTC ; absent = inchangé. Refusé si le rapprochement est clôturé définitivement. */
  montant?: number | null;
  /** Nouvelle date d'émission ; absente = inchangée. Refusée si le rapprochement est clôturé définitivement ou pour CMT/Leasing. */
  dateEmission?: string | null;
  /** Rejoue la requête après confirmation d'un dépassement du cumul des remboursements (ajouté par l'intercepteur HTTP). */
  confirmerDepassement?: boolean;
}
