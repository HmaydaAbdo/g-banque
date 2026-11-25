package staport.finance.gBanque.creditspot.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Déblocage ou remboursement compté dans l'encours d'un crédit spot à la date consultée (GBAN-71). {@code nature} vaut
 * DEBLOCAGE ou REMBOURSEMENT ; {@code dateComptee} est la date à partir de laquelle il compte (date de valeur s'il est payé,
 * date d'émission sinon).
 */
public record MouvementEncoursCreditSpotDto(
        String nature,
        Long id,
        String libelle,
        BigDecimal montant,
        String statut,
        LocalDate dateEmission,
        LocalDate dateValeur,
        LocalDate dateComptee
) {}
