package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-47 : la table des périodes calculées et le lien du détail journalier vers elle disparaissent, sans perte de données. */
class Agios93SuppressionPeriodesMigrationTest extends AbstractMigrationTest {

    @Test
    void supprimeLaTableDesPeriodesEtLeLienDuDetailJournalier() throws Exception {
        String url = baseJetable();
        migrer(url, "92");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererJournalier(st, "NULL", "'2026-10-01'");
        }

        migrer(url, null);

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM information_schema.tables WHERE table_name IN ('agios_trimestriel', 'agios_trimestriel_aud')"))
                    .isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM information_schema.columns WHERE table_name = 'agios_journalier' AND column_name = 'trimestre_id'"))
                    .isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier")).as("détail journalier conservé").isEqualTo("1");
        }
    }

    @Test
    void refuseDeSupprimerSiUnePeriodeExisteEncore() throws Exception {
        String url = baseJetable();
        migrer(url, "92");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererPeriode(st);
        }

        assertThatThrownBy(() -> migrer(url, null)).hasStackTraceContaining("V93 : agios_trimestriel contient encore des périodes");

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel")).isEqualTo("1");
        }
    }

    @Test
    void refuseDeSupprimerSiUnDetailJournalierEstEncoreRattacheAUnePeriode() throws Exception {
        String url = baseJetable();
        migrer(url, "92");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererPeriode(st);
            st.execute("DELETE FROM agios_trimestriel");
            st.execute("SET session_replication_role=replica");
            insererJournalier(st, "56", "'2026-10-01'");
            st.execute("SET session_replication_role=origin");
        }

        assertThatThrownBy(() -> migrer(url, null)).hasStackTraceContaining("V93 : des lignes de détail journalier sont encore rattachées");

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE trimestre_id = 56")).isEqualTo("1");
        }
    }

    private static void insererPeriode(Statement st) throws Exception {
        st.execute("SET session_replication_role=replica");
        st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
        st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                + "(56,3,'FACTORING',2026,10,'2026-10-01','2026-10-31',31,31,264335.14,26433.60,290768.74,'OUVERT')");
        st.execute("SET session_replication_role=origin");
    }

    private static void insererJournalier(Statement st, String trimestreId, String date) throws Exception {
        st.execute("SET session_replication_role=replica");
        st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                + "('FACTORING'," + date + ",3,50000000,50000000,5.5,100.00,10.00,110.00," + trimestreId + ",now(),0)");
        st.execute("SET session_replication_role=origin");
    }
}
