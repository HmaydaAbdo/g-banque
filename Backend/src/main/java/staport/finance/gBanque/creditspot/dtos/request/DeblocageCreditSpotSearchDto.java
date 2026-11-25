package staport.finance.gBanque.creditspot.dtos.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;

/** Critères de la liste des déblocages (recherche paginée et exports) ; un critère absent ne filtre rien. */
public record DeblocageCreditSpotSearchDto(
        Long banqueId,
        Long creditSpotId,
        String libelle,
        String observation,
        StatutDeblocageCreditSpot statut,
        BigDecimal montantMin,
        BigDecimal montantMax,
        LocalDate dateEmissionDebut,
        LocalDate dateEmissionFin,
        LocalDate dateEcheanceDebut,
        LocalDate dateEcheanceFin,
        LocalDate dateOperationDebut,
        LocalDate dateOperationFin,
        LocalDate dateValeurDebut,
        LocalDate dateValeurFin
) {}
