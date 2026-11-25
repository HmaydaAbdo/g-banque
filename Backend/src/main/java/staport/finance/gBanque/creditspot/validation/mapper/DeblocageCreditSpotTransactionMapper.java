package staport.finance.gBanque.creditspot.validation.mapper;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.validation.dto.DeblocageCreditSpotTransactionRequest;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.enums.TransactionSource;

/**
 * Construit la transaction d'un déblocage : un encaissement (crédit = montant du déblocage, TVA collectée). Le mapper ne
 * connaît aucun repository : déblocage et banque sont résolus et contrôlés par le service avant l'appel.
 */
@Component
public class DeblocageCreditSpotTransactionMapper {

    public Transaction toEntity(DeblocageCreditSpotTransactionRequest requete, DeblocageCreditSpot deblocage,
                                Banque banque, BigDecimal montantTva) {
        Transaction transaction = new Transaction();
        transaction.setReferent(deblocage.getId());
        transaction.setTransactionSource(TransactionSource.CREDIT_SPOT_DEBLOCAGE);
        transaction.setLibelle(requete.libelle() != null ? requete.libelle() : deblocage.getLibelle());
        transaction.setObservation(requete.observation() != null ? requete.observation() : deblocage.getObservation());
        transaction.setDateEmission(deblocage.getDateEmission());
        transaction.setDateValeur(requete.dateValeur());
        transaction.setDateOperations(requete.dateOperation());
        transaction.setBanqueDePrelevement(banque);
        transaction.setDebit(BigDecimal.ZERO);
        transaction.setCredit(deblocage.getMontant());
        transaction.setTvaCollectee(montantTva);
        return transaction;
    }
}
