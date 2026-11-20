package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios6465BmceMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesDeuxAgiosEtRattacheLeursJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "69");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=64"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:2:2026:187638.4300:134403.2300");
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=65"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:2:2026:47874.1900:47874.2200");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=64")).isEqualTo("-53235.2000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=65")).isEqualTo("0.0300");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (64,65) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (3921,3922)")).isEqualTo("182277.45:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (13,24)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=64 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("64:187638.43");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=65 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("65:47874.19");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=47874.23 WHERE id=3922");
        }
        assertThatThrownBy(() -> migrer(url, "69")).hasStackTraceContaining("V69 : agios 64 et 65");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (13,24)")).isEqualTo("2");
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
        migrer(url, "68");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (2,now(),now(),'TEST','AGENCE','BMCE','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (53,2,0,'CLOTURE_DEFINITIVE','2026-07-10',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(64,2,134403.23,'PAYE','AGIOS / 2 EME TRIMESTRE 2026','AGIOS / 2 EME TRIMESTRE 2026','2026-07-10','2026-07-10','2026-07-01'),"
                    + "(65,2,47874.22,'PAYE','AGIOS / 2 EME TRIMESTRE 2026','AGIOS / 2 EME TRIMESTRE 2026','2026-07-10','2026-07-10','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3921,64,2,53,134403.23,0,0,0,'AGIOS','AGIOS / 2 EME TRIMESTRE 2026','AGIOS / 2 EME TRIMESTRE 2026','2026-07-10','2026-07-10','2026-07-01'),"
                    + "(3922,65,2,53,47874.22,0,0,0,'AGIOS','AGIOS / 2 EME TRIMESTRE 2026','AGIOS / 2 EME TRIMESTRE 2026','2026-07-10','2026-07-10','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(13,2,'PREFINANCEMENT',2026,2,'2026-04-01','2026-06-30',91,91,43521.66,4352.53,47874.19,'CLOTURE'),"
                    + "(24,2,'DROIT_CONSTATE',2026,2,'2026-04-01','2026-06-30',91,91,170580.21,17058.22,187638.43,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-04-01',2,1000000,1000000,4.85,100.00,10.00,110.00,13,now(),0),('PREFINANCEMENT','2026-06-30',2,2000000,2000000,4.85,200.00,20.00,47764.19,13,now(),0),"
                    + "('DROIT_CONSTATE','2026-04-01',2,1000000,1000000,4.85,100.00,10.00,110.00,24,now(),0),('DROIT_CONSTATE','2026-06-30',2,2000000,2000000,4.85,200.00,20.00,187528.43,24,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
