package staport.finance.gBanque.creditspot.validation.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.services.AgiosCreditSpotSynchronisation;
import staport.finance.gBanque.creditspot.services.ReglesRemboursementCreditSpot;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.handlers.TransactionReversalHandler;

/**
 * Annulation de la transaction d'un remboursement : il redevient PREVU, dates d'opération et de valeur effacées. Refusé si le
 * crédit est archivé (un crédit archivé ne reçoit plus de remboursement prévu) ; un remboursement qui redevient prévu ne
 * peut jamais faire dépasser les déblocages. Son agios redevient prévisionnel (refusé s'il est rapproché) et ceux des autres
 * remboursements du crédit sont recalculés.
 */
@Component
public class RemboursementCreditSpotReversalHandler implements TransactionReversalHandler {

    private final RemboursementCreditSpotRepository repository;
    private final ReglesRemboursementCreditSpot regles;
    private final AgiosCreditSpotSynchronisation agios;

    public RemboursementCreditSpotReversalHandler(RemboursementCreditSpotRepository repository, ReglesRemboursementCreditSpot regles,
                                                  AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.regles = regles;
        this.agios = agios;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.CREDIT_SPOT_REMBOURSEMENT;
    }

    @Override
    public void reset(Long referentId) {
        RemboursementCreditSpot remboursement = repository.findById(referentId)
                .orElseThrow(() -> new ResourceNotFoundException("Remboursement de crédit spot introuvable: " + referentId));
        regles.exigerCreditActif(remboursement.getCreditSpot());
        agios.supprimerAgios(referentId);
        remboursement.setStatut(StatutRemboursementCreditSpot.PREVU);
        remboursement.setDateOperation(null);
        remboursement.setDateValeur(null);
        repository.save(remboursement);
        agios.recalculer(remboursement.getCreditSpot());
    }
}
