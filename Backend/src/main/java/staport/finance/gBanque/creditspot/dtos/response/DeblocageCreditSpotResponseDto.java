package staport.finance.gBanque.creditspot.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;

public record DeblocageCreditSpotResponseDto(
        Long id,
        Long creditSpotId,
        Long banqueId,
        String banqueNom,
        BigDecimal creditPlafond,
        LocalDate creditDateDebut,
        LocalDate creditDateFin,
        String libelle,
        String observation,
        BigDecimal montant,
        LocalDate dateEmission,
        LocalDate dateEcheance,
        StatutDeblocageCreditSpot statut,
        LocalDate dateOperation,
        LocalDate dateValeur
) {}
