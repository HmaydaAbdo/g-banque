package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios16AwbMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLeCalculeFinanceSansModifierLaTransactionCloturee() throws Exception {
        String url = preparerSource();
        migrer(url, "34");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee FROM agios WHERE id=16"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:4:2025");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=16")).isEqualTo("88965.6100");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=16")).isEqualTo("85784.0200");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=16")).isEqualTo("-3181.5900");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id=63 AND referent=16 AND debit=85784.02 AND tva_deductible=0 AND date_operations='2026-01-07' AND date_valeur='2026-01-01'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=2 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier")).isEqualTo("0");
        }
    }

    @Test
    void refuseUneTransactionDivergente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=85784.03 WHERE id=63");
        }
        assertThatThrownBy(() -> migrer(url, "34")).hasStackTraceContaining("état source agios 16");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=16 AND montant_calcule IS NULL AND type_agios IS NULL")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneTransactionAbsente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("DELETE FROM transaction WHERE id=63");
        }
        assertThatThrownBy(() -> migrer(url, "34")).hasStackTraceContaining("état source agios 16");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=16 AND montant_calcule IS NULL AND type_agios IS NULL")).isEqualTo("1");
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
        migrer(url, "33");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (2,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (2,1,123.45,'CLOTURE_DEFINITIVE','2026-01-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (16,1,85784.02,'PAYE','INTERET DEBITEURS','INTERET DEBITEURS','2026-01-01','2026-01-07','2026-01-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES (63,16,1,2,85784.02,0,0,0,'AGIOS','INTERET DEBITEURS','INTERET DEBITEURS','2026-01-01','2026-01-07','2026-01-01')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
