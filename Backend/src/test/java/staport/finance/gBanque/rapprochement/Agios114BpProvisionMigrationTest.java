package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios114BpProvisionMigrationTest extends AbstractMigrationTest {

    @Test
    void deplaceLAgiosVersUneProvisionPrevue() throws Exception {
        String url = preparerSource();
        migrer(url, "86");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=114")).isEqualTo("0");
            assertThat(texte(st, "SELECT banque_id || ':' || montant || ':' || sens || ':' || motif || ':' || status || ':' || date_emission || ':' || libelle FROM provision"))
                    .isEqualTo("7:79579.5000:DECAISSEMENT:AGIOS:PREVU:2026-06-30:COMPLEMENT / AGIOS T2 2026");
            assertThat(texte(st, "SELECT count(*) FROM provision")).isEqualTo("1");
        }
    }

    @Test
    void refuseUnAgiosDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios SET montant=79579.51 WHERE id=114");
        }
        assertThatThrownBy(() -> migrer(url, "86")).hasStackTraceContaining("V86 : agios 114");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=114")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM provision")).isEqualTo("0");
        }
    }

    @Test
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM provision")).isEqualTo("0");
        }
    }

    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "85");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(114,7,79579.50,'PREVU','COMPLEMENT / AGIOS T2 2026','COMPLEMENT / AGIOS T2 2026','2026-06-30')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
