package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios46BmceMigrationTestMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "54");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=46"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:1:2026:33425.1400:1711.6400");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=46")).isEqualTo("-31713.5000");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=2065 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=2065")).isEqualTo("1711.64:155.60:30");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=65")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=46 AND trimestre_id IS NULL")).isEqualTo("2:33425.14");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=1711.65 WHERE id=2065");
        }
        assertThatThrownBy(() -> migrer(url, "54")).hasStackTraceContaining("V54 : agios 46");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=65")).isEqualTo("1");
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
        migrer(url, "53");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (2,now(),now(),'TEST','AGENCE','BMCE','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (30,2,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(46,2,1711.64,'PAYE','AGIOS 1 ER TRIMESTRE','AGIOS 1 ER TRIMESTRE','2026-04-10','2026-04-10','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(2065,46,2,30,1711.64,0,155.60,0,'AGIOS','AGIOS 1 ER TRIMESTRE','AGIOS 1 ER TRIMESTRE','2026-04-10','2026-04-10','2026-04-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(65,2,'DROIT_CONSTATE',2026,1,'2026-01-01','2026-03-31',90,90,30386.39,3038.75,33425.14,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-01-01',2,1000000,1000000,4.85,100.00,10.00,110.00,65,now(),0),('DROIT_CONSTATE','2026-03-31',2,2000000,2000000,4.85,200.00,20.00,33315.14,65,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
