import { TransactionResponseDto } from '../dtos/TransactionResponseDto';
import { TransactionSource } from '../dtos/TransactionSource';

/**
 * Règles d'édition d'une transaction, partagées par les deux dialogues « Modifier une transaction »
 * (détail d'un rapprochement, encours d'un rapprochement). Le backend reste l'autorité : ces règles ne font que
 * verrouiller en amont ce qu'il refuserait.
 */

/** Sources dont la date d'émission est celle de l'échéance : non modifiable depuis la transaction. */
const SOURCES_DATE_EMISSION_VERROUILLEE: readonly TransactionSource[] = [TransactionSource.CMT, TransactionSource.LEASING];

/** Montant et date d'émission ne se modifient plus une fois le rapprochement clôturé définitivement. */
export function montantEtDateEmissionModifiables(transaction: TransactionResponseDto): boolean {
  return transaction.statutRapprochement !== 'CLOTURE_DEFINITIVE';
}

/** La date d'émission est modifiable si le rapprochement n'est pas clôturé définitivement et si la source l'autorise. */
export function dateEmissionModifiable(transaction: TransactionResponseDto): boolean {
  return montantEtDateEmissionModifiables(transaction)
    && !SOURCES_DATE_EMISSION_VERROUILLEE.includes(transaction.transactionSource);
}

/** Montant TTC de l'opération : débit en décaissement, crédit en encaissement. */
export function montantTransaction(transaction: TransactionResponseDto): number {
  return Number(transaction.debit) > 0 ? Number(transaction.debit) : Number(transaction.credit);
}

/**
 * TVA conservant le taux effectif de l'opération quand son montant change (arrondie au centime). Le serveur
 * borne le résultat ; l'utilisateur peut le corriger avant d'enregistrer.
 */
export function tvaProportionnelle(ancienMontant: number, ancienneTva: number, nouveauMontant: number): number {
  if (!(ancienMontant > 0) || !(ancienneTva > 0) || !(nouveauMontant > 0)) {
    return 0;
  }
  return Math.round((ancienneTva * nouveauMontant / ancienMontant) * 100) / 100;
}
