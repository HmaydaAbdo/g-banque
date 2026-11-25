import { TransactionResponseDto } from '../dtos/TransactionResponseDto';
import { TransactionSource } from '../dtos/TransactionSource';
import {
  dateEmissionModifiable,
  montantEtDateEmissionModifiables,
  montantTransaction,
  tvaProportionnelle,
} from './edition-transaction';

function transaction(partiel: Partial<TransactionResponseDto>): TransactionResponseDto {
  return {
    id: 1, debit: 1000, credit: 0, statutRapprochement: 'EN_COURS', transactionSource: TransactionSource.CHEQUE,
    ...partiel,
  } as TransactionResponseDto;
}

describe('edition-transaction', () => {
  it('montant et date d\'émission modifiables tant que le rapprochement n\'est pas clôturé définitivement', () => {
    expect(montantEtDateEmissionModifiables(transaction({ statutRapprochement: 'EN_COURS' }))).toBeTrue();
    expect(montantEtDateEmissionModifiables(transaction({ statutRapprochement: 'CLOTURE_PROVISOIRE' }))).toBeTrue();
    expect(montantEtDateEmissionModifiables(transaction({ statutRapprochement: 'CLOTURE_DEFINITIVE' }))).toBeFalse();
  });

  it('la date d\'émission est verrouillée en clôture définitive et pour CMT et Leasing', () => {
    expect(dateEmissionModifiable(transaction({}))).toBeTrue();
    expect(dateEmissionModifiable(transaction({ statutRapprochement: 'CLOTURE_DEFINITIVE' }))).toBeFalse();
    expect(dateEmissionModifiable(transaction({ transactionSource: TransactionSource.CMT }))).toBeFalse();
    expect(dateEmissionModifiable(transaction({ transactionSource: TransactionSource.LEASING }))).toBeFalse();
  });

  it('le montant est le débit en décaissement, le crédit en encaissement', () => {
    expect(montantTransaction(transaction({ debit: 250, credit: 0 }))).toBe(250);
    expect(montantTransaction(transaction({ debit: 0, credit: 400 }))).toBe(400);
  });

  it('la TVA garde le taux effectif de l\'opération, arrondie au centime', () => {
    expect(tvaProportionnelle(1200, 200, 2400)).toBe(400);
    expect(tvaProportionnelle(1000, 166.67, 500)).toBe(83.34);
  });

  it('pas de TVA si l\'opération n\'en avait pas ou si un montant est nul', () => {
    expect(tvaProportionnelle(1000, 0, 2000)).toBe(0);
    expect(tvaProportionnelle(0, 100, 2000)).toBe(0);
    expect(tvaProportionnelle(1000, 100, 0)).toBe(0);
  });
});
