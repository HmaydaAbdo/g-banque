package staport.finance.gBanque.creditspot.validation.mapper;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.validation.dto.RemboursementCreditSpotTransactionRequest;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.enums.TransactionSource;

/**
 * Construit la transaction d'un remboursement : un décaissement (débit = montant du remboursement, TVA déductible). Le mapper ne
 * connaît aucun repository : remboursement et banque sont résolus et contrôlés par le service avant l'appel.
 */
@Component
public class RemboursementCreditSpotTransactionMapper {

    public Transaction toEntity(RemboursementCreditSpotTransactionRequest requete, RemboursementCreditSpot remboursement,
                                Banque banque, BigDecimal montantTva) {
        Transaction transaction = new Transaction();
        transaction.setReferent(remboursement.getId());
        transaction.setTransactionSource(TransactionSource.CREDIT_SPOT_REMBOURSEMENT);
        transaction.setLibelle(requete.libelle() != null ? requete.libelle() : remboursement.getLibelle());
        transaction.setObservation(requete.observation() != null ? requete.observation() : remboursement.getObservation());
        transaction.setDateEmission(remboursement.getDateEmission());
        transaction.setDateValeur(requete.dateValeur());
        transaction.setDateOperations(requete.dateOperation());
        transaction.setBanqueDePrelevement(banque);
        transaction.setDebit(remboursement.getMontant());
        transaction.setCredit(BigDecimal.ZERO);
        transaction.setTvaDeductible(montantTva);
        return transaction;
    }
}
