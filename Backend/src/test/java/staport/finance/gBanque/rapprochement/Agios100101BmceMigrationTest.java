package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios100101BmceMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesDeuxAgiosEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "79");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=100"))
                    .isEqualTo("PREFINANCEMENT:3:20250.9200:18831.1700");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=101"))
                    .isEqualTo("DROIT_CONSTATE:3:151261.8900:145975.5600");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (100,101) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (6057,6058)")).isEqualTo("164806.73:14982.43");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (32,39)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=100 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("100:20250.92");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=101 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("101:151261.89");
        }
    }

    @Test
    void refuseUneTvaDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET tva_deductible=1711.93 WHERE id=6057");
        }
        assertThatThrownBy(() -> migrer(url, "79")).hasStackTraceContaining("V79 : agios 100 et 101");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (32,39)")).isEqualTo("2");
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
        migrer(url, "78");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (2,now(),now(),'TEST','AGENCE','BMCE','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (73,2,0,'CLOTURE_DEFINITIVE','2026-10-09',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(100,2,18831.17,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-09','2026-10-01'),"
                    + "(101,2,145975.56,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-09','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(6057,100,2,73,18831.17,0,1711.92,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-09','2026-10-01'),"
                    + "(6058,101,2,73,145975.56,0,13270.51,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-09','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(32,2,'DROIT_CONSTATE',2026,3,'2026-07-01','2026-09-30',92,92,137510.60,13751.29,151261.89,'OUVERT'),"
                    + "(39,2,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',92,92,18409.64,1841.28,20250.92,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-07-01',2,1000000,1000000,5.75,100.00,10.00,110.00,32,now(),0),('DROIT_CONSTATE','2026-09-30',2,2000000,2000000,5.75,200.00,20.00,151151.89,32,now(),0),"
                    + "('PREFINANCEMENT','2026-07-01',2,1000000,1000000,4.85,100.00,10.00,110.00,39,now(),0),('PREFINANCEMENT','2026-09-30',2,2000000,2000000,4.85,200.00,20.00,20140.92,39,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
