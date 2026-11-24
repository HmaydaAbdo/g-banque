package staport.finance.gBanque.creditspot.dtos.request;

import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;

/** Critères de la liste des crédits spot (recherche paginée et exports) ; un critère absent ne filtre rien. */
public record CreditSpotSearchDto(
        Long banqueId,
        StatutCreditSpot statut
) {}
