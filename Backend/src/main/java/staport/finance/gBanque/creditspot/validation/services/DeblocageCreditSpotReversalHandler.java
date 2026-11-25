package staport.finance.gBanque.creditspot.validation.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.services.AgiosCreditSpotSynchronisation;
import staport.finance.gBanque.creditspot.services.ReglesDeblocageCreditSpot;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.handlers.TransactionReversalHandler;

/**
 * Annulation de la transaction d'un déblocage : il redevient PREVU, dates d'opération et de valeur effacées. Refusé si le
 * crédit est archivé (un crédit archivé ne reçoit plus de déblocage prévu), ou si les remboursements payés du crédit
 * dépasseraient alors ses déblocages payés. Les agios des remboursements du crédit sont recalculés : une chronologie
 * devenue impossible (remboursement payé sans déblocage payé avant lui) fait échouer l'annulation.
 */
@Component
public class DeblocageCreditSpotReversalHandler implements TransactionReversalHandler {

    private final DeblocageCreditSpotRepository repository;
    private final ReglesDeblocageCreditSpot regles;
    private final AgiosCreditSpotSynchronisation agios;

    public DeblocageCreditSpotReversalHandler(DeblocageCreditSpotRepository repository, ReglesDeblocageCreditSpot regles,
                                              AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.regles = regles;
        this.agios = agios;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.CREDIT_SPOT_DEBLOCAGE;
    }

    @Override
    public void reset(Long referentId) {
        DeblocageCreditSpot deblocage = repository.findById(referentId)
                .orElseThrow(() -> new ResourceNotFoundException("Déblocage de crédit spot introuvable: " + referentId));
        regles.exigerCreditActif(deblocage.getCreditSpot());
        regles.verifierCouvertureRemboursements(deblocage.getCreditSpot().getId(), referentId, deblocage.getMontant(), false);
        deblocage.setStatut(StatutDeblocageCreditSpot.PREVU);
        deblocage.setDateOperation(null);
        deblocage.setDateValeur(null);
        repository.save(deblocage);
        agios.recalculer(deblocage.getCreditSpot());
    }
}
