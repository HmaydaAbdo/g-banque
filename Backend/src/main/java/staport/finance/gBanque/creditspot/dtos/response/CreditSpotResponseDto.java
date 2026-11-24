package staport.finance.gBanque.creditspot.dtos.response;

import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreditSpotResponseDto(
        Long id,
        Long banqueId,
        String banqueNom,
        BigDecimal plafond,
        BigDecimal tauxAnnuel,
        LocalDate dateDebut,
        LocalDate dateFin,
        StatutCreditSpot statut
) {}
