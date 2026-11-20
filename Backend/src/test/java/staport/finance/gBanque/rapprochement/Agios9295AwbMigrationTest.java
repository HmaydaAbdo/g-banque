package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios9295AwbMigrationTest extends AbstractMigrationTest {

    @Test
    void fusionneLesDebitsEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "77");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=92"))
                    .isEqualTo("FACILITE_CAISSE:3:72599.7800:74394.8400:72599.7800");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=94"))
                    .isEqualTo("DROIT_CONSTATE:3:160333.8500:160334.0800:160333.8500");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=92")).isEqualTo("-1795.0600");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=94")).isEqualTo("-0.2300");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id IN (93,95)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id IN (5991,5993)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (92,94) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) || ':' || count(*) FROM transaction WHERE rapprochement_id=69")).isEqualTo("232933.63:0.00:2");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (17,28)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=92 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("92:74394.84");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=94 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("94:160334.08");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=678.28 WHERE id=5991");
        }
        assertThatThrownBy(() -> migrer(url, "77")).hasStackTraceContaining("V77 : agios 92 à 95");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (17,28)")).isEqualTo("2");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id IN (93,95)")).isEqualTo("2");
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
        migrer(url, "76");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (69,1,0,'CLOTURE_DEFINITIVE','2026-10-08',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(92,1,71921.51,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(93,1,678.27,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(94,1,112608.34,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(95,1,47725.51,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5990,92,1,69,71921.51,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(5991,93,1,69,678.27,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(5992,94,1,69,112608.34,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01'),"
                    + "(5993,95,1,69,47725.51,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-08','2026-10-08','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(17,1,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',81,92,67631.70,6763.14,74394.84,'OUVERT'),"
                    + "(28,1,'DROIT_CONSTATE',2026,3,'2026-07-01','2026-09-30',92,92,145758.36,14575.72,160334.08,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',1,-1000000,1000000,5.75,100.00,10.00,110.00,17,now(),0),('FACILITE_CAISSE','2026-09-30',1,-2000000,2000000,5.75,200.00,20.00,74284.84,17,now(),0),"
                    + "('DROIT_CONSTATE','2026-07-01',1,1000000,1000000,5.75,100.00,10.00,110.00,28,now(),0),('DROIT_CONSTATE','2026-09-30',1,2000000,2000000,5.75,200.00,20.00,160224.08,28,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
