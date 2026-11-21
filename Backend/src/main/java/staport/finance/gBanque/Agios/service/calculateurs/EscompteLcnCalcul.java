package staport.finance.gBanque.Agios.service.calculateurs;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Calcul d'un escompte LCN : dates de valeur et d'échéance incluses. */
public final class EscompteLcnCalcul {
    private static final BigDecimal DIVISEUR = new BigDecimal("36000");
    private static final BigDecimal CENT = new BigDecimal("100");

    /** TVA retenue pour le calculé TTC tant que le taux réel n'a pas été saisi au rapprochement. */
    public static final BigDecimal TVA_PAR_DEFAUT = new BigDecimal("10");

    private EscompteLcnCalcul() { }

    public record Resultat(long jours, BigDecimal interetsHt, BigDecimal tva, BigDecimal totalTtc) { }

    public static Resultat calculer(BigDecimal montant, BigDecimal tauxAnnuel, BigDecimal tauxTva,
                                    LocalDate dateValeur, LocalDate echeance) {
        Objects.requireNonNull(montant, "Le montant de la LCN est obligatoire");
        Objects.requireNonNull(tauxAnnuel, "Le taux d'escompte est obligatoire");
        Objects.requireNonNull(tauxTva, "Le taux de TVA est obligatoire");
        Objects.requireNonNull(dateValeur, "La date de valeur est obligatoire");
        Objects.requireNonNull(echeance, "La date d'échéance est obligatoire");
        if (montant.signum() <= 0 || tauxAnnuel.signum() < 0 || tauxTva.signum() < 0
                || tauxTva.compareTo(CENT) > 0 || echeance.isBefore(dateValeur)) {
            throw new IllegalArgumentException("Données de calcul de l'escompte LCN invalides");
        }
        long jours = ChronoUnit.DAYS.between(dateValeur, echeance) + 1;
        BigDecimal ht = montant.multiply(tauxAnnuel).multiply(BigDecimal.valueOf(jours))
                .divide(DIVISEUR, 2, RoundingMode.HALF_UP);
        BigDecimal tva = ht.multiply(tauxTva).divide(CENT, 2, RoundingMode.HALF_UP);
        return new Resultat(jours, ht, tva, ht.add(tva));
    }
}
