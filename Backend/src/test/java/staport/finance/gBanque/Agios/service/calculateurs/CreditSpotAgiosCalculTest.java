package staport.finance.gBanque.Agios.service.calculateurs;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Mouvement;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Part;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-70 : calcul des agios d'un crédit spot, « premier débloqué, premier remboursé », en dates de valeur. */
class CreditSpotAgiosCalculTest {

    private static final BigDecimal TAUX = new BigDecimal("6");

    private static Mouvement m(long id, String montant, int mois, int jour, int annee) {
        return new Mouvement(id, new BigDecimal(montant), LocalDate.of(annee, mois, jour));
    }

    @Test
    @DisplayName("Un remboursement consomme les déblocages du plus ancien au plus récent ; jours : déblocage exclu, remboursement inclus")
    void fifo() {
        var d1 = m(1, "100000.00", 12, 10, 2026);
        var d2 = m(2, "50000.00", 12, 20, 2026);
        var r1 = m(10, "120000.00", 1, 9, 2027);
        var r2 = m(11, "30000.00", 1, 19, 2027);

        // Ordre de saisie volontairement désordonné : le calcul trie par date de valeur.
        var resultats = CreditSpotAgiosCalcul.calculer(TAUX, List.of(d2, d1), List.of(r2, r1));

        assertThat(resultats.keySet()).containsExactly(10L, 11L);
        assertThat(resultats.get(10L).parts()).containsExactly(
                new Part(1L, LocalDate.of(2026, 12, 10), new BigDecimal("100000.00"), 30),
                new Part(2L, LocalDate.of(2026, 12, 20), new BigDecimal("20000.00"), 20));
        // (100 000 × 30 + 20 000 × 20) × 6 / 36 000 = 566,666… → 566,67 (un seul arrondi)
        assertThat(resultats.get(10L).interetsHt()).isEqualByComparingTo("566.67");
        assertThat(resultats.get(11L).parts()).containsExactly(
                new Part(2L, LocalDate.of(2026, 12, 20), new BigDecimal("30000.00"), 30));
        assertThat(resultats.get(11L).interetsHt()).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Déblocage et remboursement le même jour : zéro jour, zéro intérêt")
    void memeJour() {
        var r = CreditSpotAgiosCalcul.calculer(TAUX, List.of(m(1, "1000.00", 1, 5, 2027)), List.of(m(2, "1000.00", 1, 5, 2027)));
        assertThat(r.get(2L).interetsHt()).isEqualByComparingTo("0.00");
        assertThat(r.get(2L).parts()).extracting(Part::jours).containsExactly(0L);
    }

    @Test
    @DisplayName("À dates égales, l'ordre suit l'identifiant")
    void dateEgaleOrdreParIdentifiant() {
        var r = CreditSpotAgiosCalcul.calculer(TAUX,
                List.of(m(2, "100.00", 1, 1, 2027), m(1, "100.00", 1, 1, 2027)),
                List.of(m(5, "100.00", 1, 31, 2027)));
        assertThat(r.get(5L).parts()).extracting(Part::deblocageId).containsExactly(1L);
    }

    @Test
    @DisplayName("Chronologie impossible : remboursement au-delà de ce qui est débloqué à sa date de valeur")
    void chronologieImpossible() {
        assertThatThrownBy(() -> CreditSpotAgiosCalcul.calculer(TAUX,
                List.of(m(1, "100000.00", 1, 15, 2027)), List.of(m(2, "100000.00", 1, 10, 2027))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Chronologie impossible").hasMessageContaining("10/01/2027").hasMessageContaining("100 000,00");
        assertThatThrownBy(() -> CreditSpotAgiosCalcul.calculer(TAUX,
                List.of(m(1, "100.00", 1, 1, 2027)), List.of(m(2, "100.01", 1, 10, 2027))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("0,01");
    }

    @Test
    @DisplayName("Sans remboursement payé : aucun agios ; taux absent ou négatif : refus")
    void casLimites() {
        assertThat(CreditSpotAgiosCalcul.calculer(TAUX, List.of(m(1, "100.00", 1, 1, 2027)), List.of())).isEmpty();
        assertThatThrownBy(() -> CreditSpotAgiosCalcul.calculer(null, List.of(), List.of())).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> CreditSpotAgiosCalcul.calculer(new BigDecimal("-1"), List.of(), List.of()))
                .isInstanceOf(ValidationException.class);
    }
}
