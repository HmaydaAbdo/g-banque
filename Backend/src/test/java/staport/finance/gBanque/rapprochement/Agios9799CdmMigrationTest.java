package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios9799CdmMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesTroisAgiosEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "78");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=97"))
                    .isEqualTo("PREFINANCEMENT:3:25787.4900:25353.6900");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=98"))
                    .isEqualTo("FACILITE_CAISSE:3:27502.5700:26831.1500");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=99"))
                    .isEqualTo("DROIT_CONSTATE:3:66875.8000:64839.4000");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (97,98,99) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("3");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (6047,6048,6049)")).isEqualTo("117024.24:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (19,33,40)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=97 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("97:25787.49");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=98 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("98:27502.57");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=99 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("99:66875.80");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=26831.16 WHERE id=6048");
        }
        assertThatThrownBy(() -> migrer(url, "78")).hasStackTraceContaining("V78 : agios 97 à 99");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (19,33,40)")).isEqualTo("3");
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
        migrer(url, "77");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (68,4,0,'CLOTURE_DEFINITIVE','2026-10-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(97,4,25353.69,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01'),"
                    + "(98,4,26831.15,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01'),"
                    + "(99,4,64839.40,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(6047,97,4,68,25353.69,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01'),"
                    + "(6048,98,4,68,26831.15,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01'),"
                    + "(6049,99,4,68,64839.40,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-09','2026-10-01','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(19,4,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',92,92,25002.35,2500.22,27502.57,'OUVERT'),"
                    + "(33,4,'DROIT_CONSTATE',2026,3,'2026-07-01','2026-09-30',92,92,60796.09,6079.71,66875.80,'OUVERT'),"
                    + "(40,4,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',92,92,23443.26,2344.23,25787.49,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',4,-1000000,1000000,5.75,100.00,10.00,110.00,19,now(),0),('FACILITE_CAISSE','2026-09-30',4,-2000000,2000000,5.75,200.00,20.00,27392.57,19,now(),0),"
                    + "('DROIT_CONSTATE','2026-07-01',4,1000000,1000000,5.75,100.00,10.00,110.00,33,now(),0),('DROIT_CONSTATE','2026-09-30',4,2000000,2000000,5.75,200.00,20.00,66765.80,33,now(),0),"
                    + "('PREFINANCEMENT','2026-07-01',4,1000000,1000000,4.85,100.00,10.00,110.00,40,now(),0),('PREFINANCEMENT','2026-09-30',4,2000000,2000000,4.85,200.00,20.00,25677.49,40,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
