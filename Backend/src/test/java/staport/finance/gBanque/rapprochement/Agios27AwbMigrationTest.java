package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios27AwbMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "44");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=27"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:1:2026:122647.2800:118207.1700");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=27")).isEqualTo("-4440.1100");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1787 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1787")).isEqualTo("118207.17:10746.11:25");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=1")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=27 AND trimestre_id IS NULL")).isEqualTo("2:122647.28");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=118207.18 WHERE id=1787");
        }
        assertThatThrownBy(() -> migrer(url, "44")).hasStackTraceContaining("V44 : agios 27");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=1")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE type_agios IS NULL")).isEqualTo("1");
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
        migrer(url, "43");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (25,1,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(27,1,118207.17,'PAYE','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-08','2026-04-08','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1787,27,1,25,118207.17,0,10746.11,0,'AGIOS','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-08','2026-04-08','2026-04-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(1,1,'FACILITE_CAISSE',2026,1,'2026-01-01','2026-03-31',84,90,111497.45,11149.83,122647.28,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-01-01',1,-6822581.85,6822581.85,6.9,60000.00,6000.00,66000.00,1,now(),0),('FACILITE_CAISSE','2026-01-02',1,-6822765.60,6822765.60,6.9,51497.45,5149.83,56647.28,1,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
