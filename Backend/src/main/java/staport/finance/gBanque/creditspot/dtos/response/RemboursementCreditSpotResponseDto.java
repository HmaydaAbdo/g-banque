package staport.finance.gBanque.creditspot.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;

public record RemboursementCreditSpotResponseDto(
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
        StatutRemboursementCreditSpot statut,
        LocalDate dateOperation,
        LocalDate dateValeur
) {}
