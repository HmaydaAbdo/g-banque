package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios8689CihMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesQuatreAgiosEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "75");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=86"))
                    .isEqualTo("DROIT_CONSTATE:3:20081.0900:20081.1100");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=89"))
                    .isEqualTo("FACILITE_CAISSE:3:39929.7600:39929.8600");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=88"))
                    .isEqualTo("PREFINANCEMENT:3:102027.0800:100524.4800");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || coalesce(montant_calcule::text,'null') || ':' || montant_facture || ':' || agios_principal_id FROM agios WHERE id=87"))
                    .isEqualTo("PREFINANCEMENT:3:null:1502.8100:88");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (86,87,88,89) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("4");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (5889,5890,5891,5892)")).isEqualTo("162038.26:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (22,36,43)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=86 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("86:20081.09");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=88 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("88:102027.08");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=89 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("89:39929.76");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=1502.82 WHERE id=5890");
        }
        assertThatThrownBy(() -> migrer(url, "75")).hasStackTraceContaining("V75 : agios 86 à 89");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (22,36,43)")).isEqualTo("3");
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
        migrer(url, "74");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (64,8,0,'CLOTURE_DEFINITIVE','2026-09-30',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(86,8,20081.11,'PAYE','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(87,8,1502.81,'PAYE','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(88,8,100524.48,'PAYE','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(89,8,39929.86,'PAYE','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5889,86,8,64,20081.11,0,0,0,'AGIOS','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(5890,87,8,64,1502.81,0,0,0,'AGIOS','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(5891,88,8,64,100524.48,0,0,0,'AGIOS','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-09-30'),"
                    + "(5892,89,8,64,39929.86,0,0,0,'AGIOS','AGIOS / T3 2026','AGIOS / T3 2026','2026-09-30','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(22,8,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',73,92,36299.73,3630.03,39929.76,'OUVERT'),"
                    + "(36,8,'DROIT_CONSTATE',2026,3,'2026-07-01','2026-09-30',20,92,18255.55,1825.54,20081.09,'OUVERT'),"
                    + "(43,8,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',92,92,92751.64,9275.44,102027.08,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',8,-1000000,1000000,5.75,100.00,10.00,110.00,22,now(),0),('FACILITE_CAISSE','2026-09-30',8,-2000000,2000000,5.75,200.00,20.00,39819.76,22,now(),0),"
                    + "('DROIT_CONSTATE','2026-07-01',8,1000000,1000000,5.75,100.00,10.00,110.00,36,now(),0),('DROIT_CONSTATE','2026-09-30',8,2000000,2000000,5.75,200.00,20.00,19971.09,36,now(),0),"
                    + "('PREFINANCEMENT','2026-07-01',8,1000000,1000000,4.85,100.00,10.00,110.00,43,now(),0),('PREFINANCEMENT','2026-09-30',8,2000000,2000000,4.85,200.00,20.00,101917.08,43,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
