package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios9091SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesDeuxAgiosEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "76");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=90"))
                    .isEqualTo("PREFINANCEMENT:3:64859.0800:64858.7900");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=91"))
                    .isEqualTo("FACILITE_CAISSE:3:17881.4400:17881.4100");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (90,91) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (5976,5977)")).isEqualTo("82740.20:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (20,41)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=90 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("90:64859.08");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=91 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("91:17881.44");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=17881.42 WHERE id=5977");
        }
        assertThatThrownBy(() -> migrer(url, "76")).hasStackTraceContaining("V76 : agios 90 et 91");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (20,41)")).isEqualTo("2");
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
        migrer(url, "75");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM BANK','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (71,5,0,'CLOTURE_DEFINITIVE','2026-10-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(90,5,64858.79,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-01','2026-09-30','2026-10-01'),"
                    + "(91,5,17881.41,'PAYE','AGIOS T3 2026','AGIOS T3 2026','2026-10-01','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5976,90,5,71,64858.79,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-01','2026-09-30','2026-10-01'),"
                    + "(5977,91,5,71,17881.41,0,0,0,'AGIOS','AGIOS T3 2026','AGIOS T3 2026','2026-10-01','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(20,5,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',92,92,16255.85,1625.59,17881.44,'OUVERT'),"
                    + "(41,5,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',92,92,58962.80,5896.28,64859.08,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',5,-1000000,1000000,5.75,100.00,10.00,110.00,20,now(),0),('FACILITE_CAISSE','2026-09-30',5,-2000000,2000000,5.75,200.00,20.00,17771.44,20,now(),0),"
                    + "('PREFINANCEMENT','2026-07-01',5,1000000,1000000,4.85,100.00,10.00,110.00,41,now(),0),('PREFINANCEMENT','2026-09-30',5,2000000,2000000,4.85,200.00,20.00,64749.08,41,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
