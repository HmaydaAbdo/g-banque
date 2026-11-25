package staport.finance.gBanque.creditspot.validation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Validation (rapprochement) d'un remboursement de crédit spot : les champs de la transaction à créer. La TVA se saisit en
 * taux OU en montant ({@code TvaResolver}). {@code banqueId} doit être celle du crédit.
 */
public record RemboursementCreditSpotTransactionRequest(
        Long remboursementId,
        Long banqueId,
        LocalDate dateValeur,
        LocalDate dateOperation,
        Double tauxTva,
        BigDecimal montantTva,
        String libelle,
        String observation,
        Long rapprochementId
) {}
