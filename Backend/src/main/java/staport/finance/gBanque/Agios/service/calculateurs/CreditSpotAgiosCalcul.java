package staport.finance.gBanque.Agios.service.calculateurs;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Calcul des agios d'un crédit spot (GBAN-70, GBAN-87), remboursement par remboursement, dans l'ordre « premier débloqué,
 * premier remboursé ».
 *
 * <p>Chaque opération compte à sa date : la date de valeur si elle est payée, la date d'émission si elle est prévue. Les
 * remboursements payés consomment d'abord les déblocages payés, classés par date (puis par identifiant), du plus ancien au
 * plus récent ; un remboursement payé qui dépasse ce qui a été débloqué et payé à sa date de valeur est refusé : la
 * chronologie est impossible. Les remboursements prévus consomment ensuite ce qui reste dû, déblocages prévus compris,
 * dans le même ordre : c'est l'agios prévisionnel, qui court donc jusqu'à l'échéance du déblocage pour un remboursement
 * automatique. La part d'un remboursement prévu qu'aucun déblocage ne couvre encore à sa date ne porte pas d'intérêts.</p>
 *
 * <p>Pour chaque part consommée, les jours vont du lendemain de la date du déblocage jusqu'à la date du remboursement
 * incluse. Les intérêts HT du remboursement valent {@code Σ part × taux annuel × jours / 36000}, arrondis une seule fois
 * au centime.</p>
 */
public final class CreditSpotAgiosCalcul {

    private static final BigDecimal DIVISEUR = new BigDecimal("36000");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Comparator<Mouvement> CHRONOLOGIQUE =
            Comparator.comparing(Mouvement::date).thenComparing(Mouvement::id);

    private CreditSpotAgiosCalcul() { }

    /** Opération du crédit : déblocage ou remboursement, à sa date comptée (valeur si payée, émission si prévue). */
    public record Mouvement(Long id, BigDecimal montant, LocalDate date) { }

    /** Opérations du crédit, payées et prévues. */
    public record Operations(List<Mouvement> deblocagesPayes, List<Mouvement> remboursementsPayes,
                             List<Mouvement> deblocagesPrevus, List<Mouvement> remboursementsPrevus) { }

    /** Part d'un déblocage consommée par un remboursement, et ses jours d'intérêts. */
    public record Part(Long deblocageId, LocalDate dateDeblocage, BigDecimal montant, long jours) { }

    /** Calcul d'un remboursement : ses parts de déblocages et ses intérêts HT. */
    public record Resultat(Mouvement remboursement, List<Part> parts, BigDecimal interetsHt) { }

    /** Résultats de tous les remboursements du crédit, payés puis prévus, par identifiant, dans l'ordre chronologique. */
    public static Map<Long, Resultat> calculer(BigDecimal tauxAnnuel, Operations operations) {
        if (tauxAnnuel == null || tauxAnnuel.signum() < 0) {
            throw new ValidationException("Le taux du crédit spot est manquant ou négatif : impossible de calculer ses agios.");
        }
        List<Restant> payes = new ArrayList<>();
        operations.deblocagesPayes().stream().sorted(CHRONOLOGIQUE).forEach(d -> payes.add(new Restant(d)));
        Deque<Restant> restants = new ArrayDeque<>(payes);
        Map<Long, Resultat> resultats = new LinkedHashMap<>();
        for (Mouvement r : operations.remboursementsPayes().stream().sorted(CHRONOLOGIQUE).toList()) {
            resultats.put(r.id(), consommer(r, restants, tauxAnnuel, true));
        }
        List<Restant> suite = new ArrayList<>(restants);
        operations.deblocagesPrevus().forEach(d -> suite.add(new Restant(d)));
        suite.sort(Comparator.comparing((Restant d) -> d.deblocage, CHRONOLOGIQUE));
        Deque<Restant> restantsPrevus = new ArrayDeque<>(suite);
        for (Mouvement r : operations.remboursementsPrevus().stream().sorted(CHRONOLOGIQUE).toList()) {
            resultats.put(r.id(), consommer(r, restantsPrevus, tauxAnnuel, false));
        }
        return resultats;
    }

    /**
     * Le remboursement consomme les déblocages restant dus jusqu'à sa date. {@code strict} : la part non couverte est une
     * chronologie impossible ; sinon, elle ne porte pas d'intérêts.
     */
    private static Resultat consommer(Mouvement r, Deque<Restant> restants, BigDecimal tauxAnnuel, boolean strict) {
        BigDecimal aCouvrir = r.montant();
        BigDecimal nombres = BigDecimal.ZERO;
        List<Part> parts = new ArrayList<>();
        while (aCouvrir.signum() > 0) {
            Restant d = restants.peekFirst();
            if (d == null || d.deblocage.date().isAfter(r.date())) {
                if (strict) {
                    throw chronologieImpossible(r, aCouvrir);
                }
                break;
            }
            BigDecimal part = d.solde.min(aCouvrir);
            long jours = ChronoUnit.DAYS.between(d.deblocage.date(), r.date());
            parts.add(new Part(d.deblocage.id(), d.deblocage.date(), part, jours));
            nombres = nombres.add(part.multiply(BigDecimal.valueOf(jours)));
            d.solde = d.solde.subtract(part);
            aCouvrir = aCouvrir.subtract(part);
            if (d.solde.signum() == 0) {
                restants.removeFirst();
            }
        }
        BigDecimal ht = nombres.multiply(tauxAnnuel).divide(DIVISEUR, 2, RoundingMode.HALF_UP);
        return new Resultat(r, List.copyOf(parts), ht);
    }

    private static ValidationException chronologieImpossible(Mouvement r, BigDecimal nonCouvert) {
        return new ValidationException("Chronologie impossible : le remboursement du " + DATE.format(r.date()) + " ("
                + MontantFormatter.format(r.montant()) + " DH) dépasse de " + MontantFormatter.format(nonCouvert)
                + " DH ce qui a été débloqué et payé à cette date de valeur. Vérifiez les dates de valeur des déblocages et "
                + "des remboursements du crédit.");
    }

    private static final class Restant {
        private final Mouvement deblocage;
        private BigDecimal solde;

        private Restant(Mouvement deblocage) {
            this.deblocage = deblocage;
            this.solde = deblocage.montant();
        }
    }
}
