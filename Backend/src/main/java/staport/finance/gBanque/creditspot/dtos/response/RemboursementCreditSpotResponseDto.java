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
        LocalDate dateValeur,
        /** Agios du remboursement payé (null tant qu'il est prévu), lu depuis le module Agios. */
        Long agiosId,
        /** Montant TTC de l'agios : facturé s'il est rapproché, calculé sinon. */
        BigDecimal agiosTtc,
        Boolean agiosRapproche
) {}
