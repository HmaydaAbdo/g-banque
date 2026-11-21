package staport.finance.gBanque.Agios.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fiche de calcul d'un agios calculé en une seule fois (escompte LCN ou remboursement de préfinancement) : la période
 * couverte, le nombre de jours et les éléments de la formule {@code base × taux × jours / 36000}.
 */
public record AgiosFicheCalculResponseDto(

        /** {@code PAR_LCN} ou {@code PAR_REMBOURSEMENT}. */
        String periodicite,
        /** Opération à l'origine de l'agios (ex. « LCN n° 9637781 », « Remboursement du 12/05/2026 – marché M0072/026 »). */
        String origine,
        /** Premier jour compté (inclus). */
        LocalDate debut,
        /** Dernier jour compté (inclus). */
        LocalDate fin,
        long jours,
        /** Montant sur lequel les intérêts sont calculés (montant de la LCN ou du remboursement). */
        BigDecimal base,
        BigDecimal tauxAnnuel,
        BigDecimal tauxTva,
        BigDecimal interetsHt,
        BigDecimal tva,
        BigDecimal totalTtc

) {}
