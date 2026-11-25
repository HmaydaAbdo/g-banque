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
 * Calcul des agios d'un crédit spot (GBAN-70), remboursement par remboursement, dans l'ordre « premier débloqué, premier
 * remboursé ».
 *
 * <p>Les déblocages payés et les remboursements payés du crédit sont classés par date de valeur (puis par identifiant).
 * Chaque remboursement consomme les déblocages restant dus, du plus ancien au plus récent. Pour chaque part consommée, les
 * jours vont du lendemain de la date de valeur du déblocage jusqu'à la date de valeur du remboursement incluse. Les
 * intérêts HT du remboursement valent {@code Σ part × taux annuel × jours / 36000}, arrondis une seule fois au centime.</p>
 *
 * <p>Un remboursement qui dépasse ce qui a été débloqué à sa date de valeur est refusé : la chronologie est impossible.</p>
 */
public final class CreditSpotAgiosCalcul {

    private static final BigDecimal DIVISEUR = new BigDecimal("36000");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private CreditSpotAgiosCalcul() { }

    /** Opération payée du crédit : déblocage ou remboursement. */
    public record Mouvement(Long id, BigDecimal montant, LocalDate dateValeur) { }

    /** Part d'un déblocage consommée par un remboursement, et ses jours d'intérêts. */
    public record Part(Long deblocageId, LocalDate dateValeurDeblocage, BigDecimal montant, long jours) { }

    /** Calcul d'un remboursement : ses parts de déblocages et ses intérêts HT. */
    public record Resultat(Mouvement remboursement, List<Part> parts, BigDecimal interetsHt) { }

    /** Résultats par identifiant de remboursement, dans l'ordre chronologique. */
    public static Map<Long, Resultat> calculer(BigDecimal tauxAnnuel, List<Mouvement> deblocages, List<Mouvement> remboursements) {
        if (tauxAnnuel == null || tauxAnnuel.signum() < 0) {
            throw new ValidationException("Le taux du crédit spot est manquant ou négatif : impossible de calculer ses agios.");
        }
        Comparator<Mouvement> chronologique = Comparator.comparing(Mouvement::dateValeur).thenComparing(Mouvement::id);
        Deque<Restant> restants = new ArrayDeque<>();
        deblocages.stream().sorted(chronologique).forEach(d -> restants.add(new Restant(d)));

        Map<Long, Resultat> resultats = new LinkedHashMap<>();
        for (Mouvement r : remboursements.stream().sorted(chronologique).toList()) {
            BigDecimal aCouvrir = r.montant();
            BigDecimal nombres = BigDecimal.ZERO;
            List<Part> parts = new ArrayList<>();
            while (aCouvrir.signum() > 0) {
                Restant d = restants.peekFirst();
                if (d == null || d.deblocage.dateValeur().isAfter(r.dateValeur())) {
                    throw chronologieImpossible(r, aCouvrir);
                }
                BigDecimal part = d.solde.min(aCouvrir);
                long jours = ChronoUnit.DAYS.between(d.deblocage.dateValeur(), r.dateValeur());
                parts.add(new Part(d.deblocage.id(), d.deblocage.dateValeur(), part, jours));
                nombres = nombres.add(part.multiply(BigDecimal.valueOf(jours)));
                d.solde = d.solde.subtract(part);
                aCouvrir = aCouvrir.subtract(part);
                if (d.solde.signum() == 0) {
                    restants.removeFirst();
                }
            }
            BigDecimal ht = nombres.multiply(tauxAnnuel).divide(DIVISEUR, 2, RoundingMode.HALF_UP);
            resultats.put(r.id(), new Resultat(r, List.copyOf(parts), ht));
        }
        return resultats;
    }

    private static ValidationException chronologieImpossible(Mouvement r, BigDecimal nonCouvert) {
        return new ValidationException("Chronologie impossible : le remboursement du " + DATE.format(r.dateValeur()) + " ("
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
