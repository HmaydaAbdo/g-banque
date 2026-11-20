package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios82BmciMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "71");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=82"))
                    .isEqualTo("FACTORING:MENSUEL:8:2026:273581.0400:272441.8000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=82")).isEqualTo("-1139.2400");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=5245 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=5245")).isEqualTo("272441.80:0.00:62");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=75")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=82 AND trimestre_id IS NULL")).isEqualTo("2:273581.04");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=272441.81 WHERE id=5245");
        }
        assertThatThrownBy(() -> migrer(url, "71")).hasStackTraceContaining("V71 : agios 82");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=75")).isEqualTo("1");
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
        migrer(url, "70");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (62,3,0,'CLOTURE_DEFINITIVE','2026-09-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(82,3,272441.80,'PAYE','AGIOS UTILISATION LIGNE ASMN FACTORING 08/2026','AGIOS UTILISATION LIGNE ASMN FACTORING 08/2026','2026-09-01','2026-09-02','2026-09-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5245,82,3,62,272441.80,0,0,0,'AGIOS','AGIOS UTILISATION LIGNE ASMN FACTORING 08/2026','AGIOS UTILISATION LIGNE ASMN FACTORING 08/2026','2026-09-01','2026-09-02','2026-09-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(75,3,'FACTORING',2026,8,'2026-08-01','2026-08-31',31,31,248710.11,24870.93,273581.04,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACTORING','2026-08-01',3,75000000,75000000,5.5,11458.33,1145.83,12604.16,75,now(),0),('FACTORING','2026-08-31',3,75000000,75000000,5.5,11458.33,1145.83,260976.88,75,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
