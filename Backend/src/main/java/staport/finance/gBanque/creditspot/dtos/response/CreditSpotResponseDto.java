package staport.finance.gBanque.creditspot.dtos.response;

import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Crédit spot avec son encours et son disponible calculés à la date consultée (GBAN-71), jamais stockés. */
public record CreditSpotResponseDto(
        Long id,
        Long banqueId,
        String banqueNom,
        BigDecimal plafond,
        BigDecimal tauxAnnuel,
        LocalDate dateDebut,
        LocalDate dateFin,
        StatutCreditSpot statut,
        BigDecimal encours,
        BigDecimal disponible
) {}
