package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios35BpVentilationMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitEnTroisAgiosEtUneCommissionSansChangerLesTotaux() throws Exception {
        String url = preparerSource();
        migrer(url, "49");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(type_agios || ':' || montant_calcule || ':' || montant_facture, ',' ORDER BY type_agios) FROM agios WHERE libelle LIKE '%BP – T1 2026'"))
                    .isEqualTo("DROIT_CONSTATE:3119.8700:3119.8700,FACILITE_CAISSE:11334.0800:11334.0800,PREFINANCEMENT:48024.6000:48024.6000");
            assertThat(texte(st, "SELECT montant FROM commission WHERE libelle='COMMISSION SUR CAUTION T1 2026'")).isEqualTo("17196.4400");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE rapprochement_id=27")).isEqualTo("79674.99:7243.18");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE rapprochement_id=27")).isEqualTo("4");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (5,67,82)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id IS NOT NULL AND trimestre_id IS NULL")).isEqualTo("3");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=79675.00 WHERE id=1834");
        }
        assertThatThrownBy(() -> migrer(url, "49")).hasStackTraceContaining("V49 : agios 35");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (5,67,82)")).isEqualTo("3");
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
        migrer(url, "48");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (27,7,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(35,7,79674.99,'PAYE','INTERETS DEBITEURS 1ER trimestre 2026','INTERETS DEBITEURS 1ER trimestre 2026','2026-03-31','2026-04-01','2026-03-31')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1834,35,7,27,79674.99,0,7243.18,0,'AGIOS','INTERETS DEBITEURS','INTERETS DEBITEURS','2026-03-31','2026-04-01','2026-03-31')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(5,7,'FACILITE_CAISSE',2026,1,'2026-01-01','2026-03-31',90,90,10303.65,1030.43,11334.08,'CLOTURE'),"
                    + "(67,7,'DROIT_CONSTATE',2026,1,'2026-01-01','2026-03-31',13,90,2836.21,283.66,3119.87,'OUVERT'),"
                    + "(82,7,'PREFINANCEMENT',2026,1,'2026-01-01','2026-03-31',90,90,43658.52,4366.08,48024.60,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-01-01',7,-556221.97,556221.97,6,92.70,9.27,101.97,5,now(),0),"
                    + "('DROIT_CONSTATE','2026-03-19',7,-1309000,1309000,6,218.17,21.82,239.99,67,now(),0),"
                    + "('PREFINANCEMENT','2026-01-01',7,2671000,2671000,6,445.17,44.52,489.69,82,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
