package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios11BmceMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLeCalculeFinanceSansModifierLaTransactionCloturee() throws Exception {
        String url = preparerSource();
        migrer(url, "27");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee FROM agios WHERE id=11"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:4:2025");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=11")).isEqualTo("25778.4200");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=11")).isEqualTo("71010.2600");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=11")).isEqualTo("45231.8400");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id=497 AND referent=11 AND debit=71010.26 AND tva_deductible=6455.48 AND date_operations='2026-01-13' AND date_valeur='2026-01-13'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=7 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier")).isEqualTo("0");
        }
    }

    @Test
    void refuseUneTransactionDivergente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=71010.27 WHERE id=497");
        }
        assertThatThrownBy(() -> migrer(url, "27")).hasStackTraceContaining("état source agios 11");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=11 AND montant_calcule IS NULL AND type_agios IS NULL")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneTransactionAbsente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("DELETE FROM transaction WHERE id=497");
        }
        assertThatThrownBy(() -> migrer(url, "27")).hasStackTraceContaining("état source agios 11");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=11 AND montant_calcule IS NULL AND type_agios IS NULL")).isEqualTo("1");
        }
    }

    @Test
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("0");
        }
    }

    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "26");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (2,now(),now(),'TEST','AGENCE','BMCE','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (7,2,123.45,'CLOTURE_DEFINITIVE','2026-01-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (11,2,71010.26,'PAYE','PREFINANCEMENT','PREFINANCEMENT','2026-01-13','2026-01-13','2026-01-13')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES (497,11,2,7,71010.26,0,6455.48,0,'AGIOS','PREFINANCEMENT','PREFINANCEMENT','2026-01-13','2026-01-13','2026-01-13')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
