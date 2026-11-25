package staport.finance.gBanque.creditspot.dtos.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;

/** Critères de la liste des remboursements (recherche paginée et exports) ; un critère absent ne filtre rien. */
public record RemboursementCreditSpotSearchDto(
        Long banqueId,
        Long creditSpotId,
        String libelle,
        String observation,
        StatutRemboursementCreditSpot statut,
        BigDecimal montantMin,
        BigDecimal montantMax,
        LocalDate dateEmissionDebut,
        LocalDate dateEmissionFin,
        LocalDate dateOperationDebut,
        LocalDate dateOperationFin,
        LocalDate dateValeurDebut,
        LocalDate dateValeurFin
) {}
