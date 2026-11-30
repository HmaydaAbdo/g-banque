package staport.finance.gBanque.Agios.service.calculateurs;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Mouvement;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Operations;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Part;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Resultat;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-70, GBAN-87 : calcul des agios d'un crédit spot, « premier débloqué, premier remboursé », payés puis prévus. */
class CreditSpotAgiosCalculTest {

    private static final BigDecimal TAUX = new BigDecimal("6");

    private static Mouvement m(long id, String montant, int mois, int jour, int annee) {
        return new Mouvement(id, new BigDecimal(montant), LocalDate.of(annee, mois, jour));
    }

    /** Opérations payées seules. */
    private static Map<Long, Resultat> calculer(BigDecimal taux, List<Mouvement> deblocages, List<Mouvement> remboursements) {
        return CreditSpotAgiosCalcul.calculer(taux, new Operations(deblocages, remboursements, List.of(), List.of()));
    }

    @Test
    @DisplayName("Un remboursement consomme les déblocages du plus ancien au plus récent ; jours : déblocage exclu, remboursement inclus")
    void fifo() {
        var d1 = m(1, "100000.00", 12, 10, 2026);
        var d2 = m(2, "50000.00", 12, 20, 2026);
        var r1 = m(10, "120000.00", 1, 9, 2027);
        var r2 = m(11, "30000.00", 1, 19, 2027);

        // Ordre de saisie volontairement désordonné : le calcul trie par date de valeur.
        var resultats = calculer(TAUX, List.of(d2, d1), List.of(r2, r1));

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
        var r = calculer(TAUX, List.of(m(1, "1000.00", 1, 5, 2027)), List.of(m(2, "1000.00", 1, 5, 2027)));
        assertThat(r.get(2L).interetsHt()).isEqualByComparingTo("0.00");
        assertThat(r.get(2L).parts()).extracting(Part::jours).containsExactly(0L);
    }

    @Test
    @DisplayName("À dates égales, l'ordre suit l'identifiant")
    void dateEgaleOrdreParIdentifiant() {
        var r = calculer(TAUX,
                List.of(m(2, "100.00", 1, 1, 2027), m(1, "100.00", 1, 1, 2027)),
                List.of(m(5, "100.00", 1, 31, 2027)));
        assertThat(r.get(5L).parts()).extracting(Part::deblocageId).containsExactly(1L);
    }

    @Test
    @DisplayName("Chronologie impossible : remboursement au-delà de ce qui est débloqué à sa date de valeur")
    void chronologieImpossible() {
        assertThatThrownBy(() -> calculer(TAUX,
                List.of(m(1, "100000.00", 1, 15, 2027)), List.of(m(2, "100000.00", 1, 10, 2027))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Chronologie impossible").hasMessageContaining("10/01/2027").hasMessageContaining("100 000,00");
        assertThatThrownBy(() -> calculer(TAUX,
                List.of(m(1, "100.00", 1, 1, 2027)), List.of(m(2, "100.01", 1, 10, 2027))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("0,01");
    }

    @Test
    @DisplayName("Sans remboursement payé : aucun agios ; taux absent ou négatif : refus")
    void casLimites() {
        assertThat(calculer(TAUX, List.of(m(1, "100.00", 1, 1, 2027)), List.of())).isEmpty();
        assertThatThrownBy(() -> calculer(null, List.of(), List.of())).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> calculer(new BigDecimal("-1"), List.of(), List.of()))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Prévisionnel : un remboursement prévu court jusqu'à sa date d'émission, sur les déblocages prévus")
    void previsionnel() {
        // Déblocage prévu émis le 01/03, remboursement automatique prévu à l'échéance du 31/03 : 30 jours.
        var r = CreditSpotAgiosCalcul.calculer(TAUX, new Operations(List.of(), List.of(),
                List.of(m(1, "200000.00", 3, 1, 2027)), List.of(m(10, "200000.00", 3, 31, 2027))));
        assertThat(r.get(10L).parts()).containsExactly(new Part(1L, LocalDate.of(2027, 3, 1), new BigDecimal("200000.00"), 30));
        assertThat(r.get(10L).interetsHt()).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("Prévisionnel : les payés passent d'abord, les prévus consomment ce qui reste dû")
    void payesPuisPrevus() {
        var d1 = m(1, "100000.00", 3, 1, 2027);   // payé, valeur 01/03
        var d2 = m(2, "100000.00", 3, 11, 2027);  // prévu, émis 11/03
        var r1 = m(10, "150000.00", 3, 31, 2027); // payé, valeur 31/03 : seul d1 est payé, chronologie impossible
        assertThatThrownBy(() -> CreditSpotAgiosCalcul.calculer(TAUX,
                new Operations(List.of(d1), List.of(r1), List.of(d2), List.of())))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Chronologie impossible");

        var payeR = m(10, "60000.00", 3, 31, 2027);    // payé : 60 000 de d1
        var prevuR = m(11, "140000.00", 4, 10, 2027);  // prévu : 40 000 de d1 puis 100 000 de d2
        var r = CreditSpotAgiosCalcul.calculer(TAUX, new Operations(List.of(d1), List.of(payeR), List.of(d2), List.of(prevuR)));
        assertThat(r.get(10L).parts()).extracting(Part::montant).containsExactly(new BigDecimal("60000.00"));
        assertThat(r.get(11L).parts()).containsExactly(
                new Part(1L, LocalDate.of(2027, 3, 1), new BigDecimal("40000.00"), 40),
                new Part(2L, LocalDate.of(2027, 3, 11), new BigDecimal("100000.00"), 30));
        // (40 000 × 40 + 100 000 × 30) × 6 / 36 000 = 766,67
        assertThat(r.get(11L).interetsHt()).isEqualByComparingTo("766.67");
    }

    @Test
    @DisplayName("Prévisionnel : la part qu'aucun déblocage ne couvre encore ne porte pas d'intérêts, sans refus")
    void prevuNonCouvert() {
        // Déblocage payé à une date de valeur tardive (05/03), remboursement prévu émis le 03/03.
        var r = CreditSpotAgiosCalcul.calculer(TAUX, new Operations(List.of(m(1, "100000.00", 3, 5, 2027)), List.of(),
                List.of(), List.of(m(10, "100000.00", 3, 3, 2027))));
        assertThat(r.get(10L).parts()).isEmpty();
        assertThat(r.get(10L).interetsHt()).isEqualByComparingTo("0.00");
    }
}
