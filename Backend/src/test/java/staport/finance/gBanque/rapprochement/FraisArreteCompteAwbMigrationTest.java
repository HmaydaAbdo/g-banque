package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FraisArreteCompteAwbMigrationTest extends AbstractMigrationTest {

    @Test
    void reclasseLesHuitAgiosEnFraisBancairesSansToucherAuxTotaux() throws Exception {
        String url = preparerSource();
        migrer(url, "45");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id IN (29,30,31,32,69,70,71,72)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM frais_bancaire")).isEqualTo("8");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN frais_bancaire f ON f.id=t.referent WHERE t.transaction_source='FRAIS_BANCAIRE' AND t.libelle=f.libelle AND t.observation=f.observation AND t.debit=f.montant AND t.debit=110")).isEqualTo("8");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE rapprochement_id IN (25,51)")).isEqualTo("880.00:40.00");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE transaction_source='AGIOS'")).isEqualTo("0");
        }
    }

    @Test
    void refuseUnMontantDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=111 WHERE id=3963");
        }
        assertThatThrownBy(() -> migrer(url, "45")).hasStackTraceContaining("V45 : agios 29");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id IN (29,30,31,32,69,70,71,72)")).isEqualTo("8");
            assertThat(texte(st, "SELECT count(*) FROM frais_bancaire")).isEqualTo("0");
        }
    }

    @Test
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM frais_bancaire")).isEqualTo("0");
        }
    }

    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "44");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (25,1,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now()),(51,1,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            for (int i = 0; i < 4; i++) {
                int t1 = 29 + i;
                int t2 = 69 + i;
                st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                        + "(" + t1 + ",1,110,'PAYE','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-01','2026-04-08','2026-04-01'),"
                        + "(" + t2 + ",1,110,'PAYE','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01')");
                st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                        + "(" + (1789 + i) + "," + t1 + ",1,25,110,0,10,0,'AGIOS','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-01','2026-04-08','2026-04-01'),"
                        + "(" + (3963 + i) + "," + t2 + ",1,51,110,0,0,0,'AGIOS','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01')");
            }
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
