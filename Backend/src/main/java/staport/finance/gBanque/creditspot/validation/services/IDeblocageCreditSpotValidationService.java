package staport.finance.gBanque.creditspot.validation.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.validation.dto.DeblocageCreditSpotTransactionRequest;
import staport.finance.gBanque.transactions.entities.Transaction;

/** Validation d'un déblocage de crédit spot en rapprochement, et propagation des modifications de sa transaction. */
public interface IDeblocageCreditSpotValidationService {

    /** Crée la transaction (encaissement), la rattache au rapprochement et passe le déblocage à PAYE. */
    Transaction valider(DeblocageCreditSpotTransactionRequest requete);

    /** Recopie dans le déblocage les champs corrigés depuis sa transaction. */
    void synchroniser(Long deblocageId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Recopie le montant (et la date d'émission si fournie) corrigés depuis la transaction. Refusé net si le plafond du
     * crédit serait dépassé ou si les dates deviennent incohérentes avec le crédit.
     */
    void synchroniserMontant(Long deblocageId, BigDecimal montant, LocalDate dateEmission);
}
