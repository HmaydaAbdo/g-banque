package staport.finance.gBanque.Agios.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Fiche de calcul d'un agios calculé en une seule fois (escompte LCN, remboursement de préfinancement ou de crédit spot) :
 * la période couverte, le nombre de jours et les éléments de la formule {@code base × taux × jours / 36000}. Pour un
 * remboursement de crédit spot, la base se répartit sur plusieurs déblocages ({@code parts}) ; la période et les jours sont
 * alors ceux de la part la plus ancienne.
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
        BigDecimal totalTtc,
        /** Parts de déblocages remboursées (crédit spot uniquement ; vide sinon). */
        List<Part> parts

) {

    /** Part d'un déblocage remboursée : sa date de valeur, le montant consommé et ses jours d'intérêts. */
    public record Part(LocalDate dateValeurDeblocage, BigDecimal montant, long jours) { }
}
