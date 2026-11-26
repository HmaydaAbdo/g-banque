package staport.finance.gBanque.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/** GBAN-85 : le département Marchés est renommé « MARCHES » pour que ses membres reçoivent DEPT_MARCHES:&lt;rôle&gt;. */
class DepartementMarchesMigrationTest extends AbstractMigrationTest {

    @Test
    @DisplayName("V105 : « Marchés » devient « MARCHES », Finance et les appartenances restent intactes")
    void renommeLeDepartementMarches() throws Exception {
        String url = baseJetable();
        migrer(url, "104");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("INSERT INTO department(id,created_at,name) VALUES (1,now(),'Finance'),(2,now(),'Marchés')");
        }
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(id || ':' || name, ',' ORDER BY id) FROM department")).isEqualTo("1:Finance,2:MARCHES");
        }
    }

    @Test
    @DisplayName("V105 : un nom déjà correct ou une base sans département ne changent pas")
    void neToucheRienSinon() throws Exception {
        String url = baseJetable();
        migrer(url, "104");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("INSERT INTO department(id,created_at,name) VALUES (1,now(),'MARCHES')");
        }
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(id || ':' || name, ',') FROM department")).isEqualTo("1:MARCHES");
        }

        String vierge = baseJetable();
        migrer(vierge, null);
        try (var c = connexion(vierge); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM department")).isEqualTo("0");
        }
    }
}
