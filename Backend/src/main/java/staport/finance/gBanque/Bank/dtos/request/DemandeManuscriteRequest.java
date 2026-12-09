package staport.finance.gBanque.Bank.dtos.request;

import jakarta.validation.constraints.NotNull;

/**
 * Réglage « demande remplie à la main puis scannée » d'une banque (GBAN-96) : la banque refuse les demandes de caution
 * préremplies, son formulaire vierge est rempli à la main, signé, scanné puis joint à la demande.
 */
public record DemandeManuscriteRequest(
        @NotNull(message = "Indiquez si la banque exige une demande remplie à la main.")
        Boolean demandeManuscrite
) {
}
