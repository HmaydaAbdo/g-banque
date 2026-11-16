package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios15BmciMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLeFactoringMensuelSansModifierLePaiementOuLeCalcul() throws Exception {
        String url = preparerSource();
        migrer(url, "32");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee FROM agios WHERE id=15")).isEqualTo("FACTORING:MENSUEL:2:2026");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=15")).isEqualTo("143408.0600");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=15")).isEqualTo("144590.5600");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=15")).isEqualTo("1182.5000");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id=988 AND referent=15 AND debit=144590.56 AND tva_deductible=13144.60 AND date_operations='2026-03-03' AND date_valeur='2026-03-02'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=18 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
            assertThat(texte(st, "SELECT total_agios_ttc FROM agios_trimestriel WHERE id=70")).isEqualTo("143408.06");
        }
    }

    @Test
    void refuseUneTransactionAbsente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("DELETE FROM transaction WHERE id=988");
        }
        verifierRefus(url);
    }

    @Test
    void refuseUnCalculDifferent() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios_trimestriel SET total_agios_ttc=143408.07 WHERE id=70");
        }
        verifierRefus(url);
    }

    @Test
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("0");
        }
    }

    private static void verifierRefus(String url) throws Exception {
        assertThatThrownBy(() -> migrer(url, "32")).hasStackTraceContaining("état source agios 15");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=15 AND montant_calcule IS NULL AND type_agios IS NULL")).isEqualTo("1");
        }
    }

    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "31");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (18,3,123.45,'CLOTURE_DEFINITIVE','2026-02-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (15,3,144590.56,'PAYE','FACTORING','FACTORING','2026-03-02','2026-03-03','2026-03-02')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES (988,15,3,18,144590.56,0,13144.60,0,'AGIOS','FACTORING','FACTORING','2026-03-02','2026-03-03','2026-03-02')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES (70,3,'FACTORING',2026,2,'2026-02-01','2026-02-28',28,28,130370.90,13037.16,143408.06,'OUVERT')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
