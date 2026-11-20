package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios37SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "51");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=37"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:1:2026:18047.4800:18046.3600");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=37")).isEqualTo("-1.1200");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1877 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1877")).isEqualTo("18046.36:1640.58:28");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=4")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=37 AND trimestre_id IS NULL")).isEqualTo("2:18047.48");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=18046.37 WHERE id=1877");
        }
        assertThatThrownBy(() -> migrer(url, "51")).hasStackTraceContaining("V51 : agios 37");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=4")).isEqualTo("1");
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
        migrer(url, "50");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (28,5,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(37,5,18046.36,'PAYE','INETRETS 1ER TRIMESTRE','INETRETS 1ER TRIMESTRE','2026-04-01','2026-03-31','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1877,37,5,28,18046.36,0,1640.58,0,'AGIOS','INETRETS 1ER TRIMESTRE','INETRETS 1ER TRIMESTRE','2026-04-01','2026-03-31','2026-04-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(4,5,'FACILITE_CAISSE',2026,1,'2026-01-01','2026-03-31',90,90,16406.72,1640.76,18047.48,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-01-05',5,-1000000,1000000,6,166.67,16.67,183.34,4,now(),0),('FACILITE_CAISSE','2026-03-31',5,-9000000,9000000,6,16240.05,1624.09,17864.14,4,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
