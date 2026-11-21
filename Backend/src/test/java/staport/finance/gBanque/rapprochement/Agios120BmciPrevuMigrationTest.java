package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios120BmciPrevuMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosPrevuEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "81");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT status || ':' || type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant || ':' || montant_calcule || ':' || coalesce(montant_facture::text,'null') FROM agios WHERE id=120"))
                    .isEqualTo("PREVU:FACTORING:MENSUEL:10:2026:291790.3500:290768.7400:null");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=56")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=120 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("120:2:290768.74");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent=120")).isEqualTo("0");
        }
    }

    @Test
    void refuseUnPrevuDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios SET montant=291790.36 WHERE id=120");
        }
        assertThatThrownBy(() -> migrer(url, "81")).hasStackTraceContaining("V81 : agios 120");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=56")).isEqualTo("1");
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
        migrer(url, "80");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(120,3,291790.35,'PREVU','AGIOS  / MOBILISATION FACTORING DU MOIS 10/2026','AGIOS  / MOBILISATION FACTORING DU MOIS 10/2026','2026-11-02')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(56,3,'FACTORING',2026,10,'2026-10-01','2026-10-31',31,31,264335.14,26433.60,290768.74,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACTORING','2026-10-01',3,50000000,50000000,5.5,100.00,10.00,110.00,56,now(),0),('FACTORING','2026-10-31',3,60000000,60000000,5.5,200.00,20.00,290658.74,56,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
