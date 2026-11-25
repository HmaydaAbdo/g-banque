package staport.finance.gBanque.creditspot.validation.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.handlers.TransactionSyncHandler;

/** Propage la modification de la transaction d'un remboursement vers le remboursement (la transaction fait foi une fois payé). */
@Component
public class RemboursementCreditSpotSyncHandler implements TransactionSyncHandler {

    private final IRemboursementCreditSpotValidationService validationService;

    public RemboursementCreditSpotSyncHandler(IRemboursementCreditSpotValidationService validationService) {
        this.validationService = validationService;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.CREDIT_SPOT_REMBOURSEMENT;
    }

    @Override
    public void sync(Long referentId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation) {
        validationService.synchroniser(referentId, dateValeur, dateOperation, libelle, observation);
    }

    @Override
    public void syncMontant(Long referentId, BigDecimal montant, LocalDate dateEmission, boolean confirmerDepassement) {
        validationService.synchroniserMontant(referentId, montant, dateEmission);
    }
}
