package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios6061SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesDeuxAgiosEtRattacheLeursJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "66");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=60"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:2:2026:33773.5800:33773.5400");
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=61"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:2:2026:64154.0900:64153.8200");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=60")).isEqualTo("-0.0400");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=61")).isEqualTo("-0.2700");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (60,61) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (3740,3741)")).isEqualTo("97927.36:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (10,81)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=60 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("60:33773.58");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=61 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("61:64154.09");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=64153.83 WHERE id=3741");
        }
        assertThatThrownBy(() -> migrer(url, "66")).hasStackTraceContaining("V66 : agios 60 et 61");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (10,81)")).isEqualTo("2");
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
        migrer(url, "65");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM BANK','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (50,5,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(60,5,33773.54,'PAYE','INTERETS DEBITEUR AU 30-06-2026','INTERETS DEBITEUR AU 30-06-2026','2026-07-01','2026-06-30','2026-07-01'),"
                    + "(61,5,64153.82,'PAYE','INTERETS DEBITEUR AU 30-06-2026','INTERETS DEBITEUR AU 30-06-2026','2026-07-01','2026-06-30','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3740,60,5,50,33773.54,0,0,0,'AGIOS','INTERETS DEBITEUR AU 30-06-2026','INTERETS DEBITEUR AU 30-06-2026','2026-07-01','2026-06-30','2026-07-01'),"
                    + "(3741,61,5,50,64153.82,0,0,0,'AGIOS','INTERETS DEBITEUR AU 30-06-2026','INTERETS DEBITEUR AU 30-06-2026','2026-07-01','2026-06-30','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(10,5,'FACILITE_CAISSE',2026,2,'2026-04-01','2026-06-30',78,91,30703.15,3070.43,33773.58,'CLOTURE'),"
                    + "(81,5,'PREFINANCEMENT',2026,2,'2026-04-01','2026-06-30',91,91,58321.90,5832.19,64154.09,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-04-01',5,-1000000,1000000,6,100.00,10.00,110.00,10,now(),0),('FACILITE_CAISSE','2026-06-30',5,-2000000,2000000,6,200.00,20.00,33663.58,10,now(),0),"
                    + "('PREFINANCEMENT','2026-04-01',5,1000000,1000000,4.85,100.00,10.00,110.00,81,now(),0),('PREFINANCEMENT','2026-06-30',5,2000000,2000000,4.85,200.00,20.00,64044.09,81,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
