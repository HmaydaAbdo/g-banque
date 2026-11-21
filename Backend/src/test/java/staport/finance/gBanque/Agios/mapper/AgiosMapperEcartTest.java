package staport.finance.gBanque.Agios.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.Agios.entities.Agios;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** GBAN-25 : écart accepté fixé à 1 DH (borne incluse) ; au-delà, réclamation ou écart bénéfique selon le signe. */
class AgiosMapperEcartTest {

    private final AgiosMapper mapper = new AgiosMapperImpl();

    private static Agios agios(String facture, String calcule) {
        Agios a = new Agios();
        a.setMontantFacture(facture == null ? null : new BigDecimal(facture));
        a.setMontantCalcule(calcule == null ? null : new BigDecimal(calcule));
        return a;
    }

    @Test
    @DisplayName("Écart d'au plus 1 DH (borne incluse) : aucun écart, dans les deux sens")
    void ecartAccepte() {
        assertThat(mapper.natureEcart(agios("1000.00", "1000.00"), null)).isEqualTo("AUCUN_ECART");
        assertThat(mapper.natureEcart(agios("1001.00", "1000.00"), null)).isEqualTo("AUCUN_ECART");
        assertThat(mapper.natureEcart(agios("999.00", "1000.00"), null)).isEqualTo("AUCUN_ECART");
    }

    @Test
    @DisplayName("Au-delà de 1 DH : réclamation si facturé > calculé, bénéfique sinon")
    void ecartAuDelaDuSeuil() {
        assertThat(mapper.natureEcart(agios("1001.01", "1000.00"), null)).isEqualTo("RECLAMATION");
        assertThat(mapper.natureEcart(agios("998.99", "1000.00"), null)).isEqualTo("BENEFIQUE");
    }

    @Test
    @DisplayName("Les compléments s'ajoutent au facturé avant la comparaison ; sans facturé ou sans calculé, pas de nature")
    void complementsEtAbsences() {
        assertThat(mapper.natureEcart(agios("900.00", "1000.00"), new BigDecimal("100.50"))).isEqualTo("AUCUN_ECART");
        assertThat(mapper.natureEcart(agios("900.00", "1000.00"), new BigDecimal("150.00"))).isEqualTo("RECLAMATION");
        assertThat(mapper.natureEcart(agios(null, "1000.00"), null)).isNull();
        assertThat(mapper.natureEcart(agios("1000.00", null), null)).isNull();
    }
}
