package staport.finance.gBanque.creditspot.validation.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.validation.dto.RemboursementCreditSpotTransactionRequest;
import staport.finance.gBanque.transactions.entities.Transaction;

/** Validation d'un remboursement de crédit spot en rapprochement, et propagation des modifications de sa transaction. */
public interface IRemboursementCreditSpotValidationService {

    /** Crée la transaction (décaissement), la rattache au rapprochement et passe le remboursement à PAYE. */
    Transaction valider(RemboursementCreditSpotTransactionRequest requete);

    /** Recopie dans le remboursement les champs corrigés depuis sa transaction. */
    void synchroniser(Long remboursementId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Recopie le montant (et la date d'émission si fournie) corrigés depuis la transaction. Refusé net si les remboursements
     * du crédit dépasseraient alors ses déblocages (tous statuts, et payés contre payés).
     */
    void synchroniserMontant(Long remboursementId, BigDecimal montant, LocalDate dateEmission);
}
