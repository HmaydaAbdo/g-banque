package staport.finance.gBanque.leasing.echeancesLeasing.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.leasing.echeancesLeasing.services.interfaces.ILeasingValidationService;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.handlers.TransactionSyncHandler;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Gère la synchronisation d'une échéance de leasing depuis sa transaction pour
 * {@code TransactionServiceImpl} — reprend à l'identique l'ancien appel direct à
 * {@code leasingValidationService.syncEcheanceFromTransaction}.
 */
@Component
public class LeasingSyncHandler implements TransactionSyncHandler {

    private final ILeasingValidationService leasingValidationService;

    public LeasingSyncHandler(ILeasingValidationService leasingValidationService) {
        this.leasingValidationService = leasingValidationService;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.LEASING;
    }

    @Override
    public void sync(Long referentId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation) {
        leasingValidationService.syncEcheanceFromTransaction(referentId, dateValeur, dateOperation, libelle, observation);
    }

    @Override
    public void syncMontant(Long referentId, BigDecimal montant, LocalDate dateEmission, boolean confirmerDepassement) {
        leasingValidationService.syncEcheanceMontantFromTransaction(referentId, montant, dateEmission);
    }

    /** La date d'émission de la transaction reprend la date d'échéance, qui est contractuelle : elle n'est pas éditable. */
    @Override
    public boolean dateEmissionEditable() {
        return false;
    }
}
