package staport.finance.gBanque.Agios.service.calculateurs;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EscompteLcnCalculTest {
    @Test
    void valeurEtEcheanceInclusesExempleFinance() {
        var r = EscompteLcnCalcul.calculer(new BigDecimal("640200"), new BigDecimal("5.20"),
                new BigDecimal("10"), LocalDate.of(2026, 2, 25), LocalDate.of(2026, 4, 20));
        assertThat(r.jours()).isEqualTo(55);
        assertThat(r.interetsHt()).isEqualByComparingTo("5086.03");
        assertThat(r.tva()).isEqualByComparingTo("508.60");
        assertThat(r.totalTtc()).isEqualByComparingTo("5594.63");
    }

    @Test
    void dateIdentiqueCompteUnJourEtAnneeBissextileCompteLe29Fevrier() {
        var unJour = EscompteLcnCalcul.calculer(new BigDecimal("36000"), new BigDecimal("10"),
                BigDecimal.ZERO, LocalDate.of(2024, 2, 29), LocalDate.of(2024, 2, 29));
        var troisJours = EscompteLcnCalcul.calculer(new BigDecimal("36000"), new BigDecimal("10"),
                BigDecimal.ZERO, LocalDate.of(2024, 2, 28), LocalDate.of(2024, 3, 1));
        assertThat(unJour.jours()).isEqualTo(1);
        assertThat(unJour.totalTtc()).isEqualByComparingTo("10.00");
        assertThat(troisJours.jours()).isEqualTo(3);
        assertThat(troisJours.totalTtc()).isEqualByComparingTo("30.00");
    }

    @Test
    void refuseUneEcheanceAvantLaDateDeValeur() {
        assertThatThrownBy(() -> EscompteLcnCalcul.calculer(BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ZERO, LocalDate.of(2026, 2, 26), LocalDate.of(2026, 2, 25)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
