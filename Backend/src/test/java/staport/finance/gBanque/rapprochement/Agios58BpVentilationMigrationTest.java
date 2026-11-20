package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios58BpVentilationMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitEnTroisAgiosEtUneCommissionSansChangerLesTotaux() throws Exception {
        String url = preparerSource();
        migrer(url, "64");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(type_agios || ':' || montant_calcule || ':' || montant_facture, ',' ORDER BY type_agios) FROM agios WHERE libelle LIKE '%BP – T2 2026'"))
                    .isEqualTo("DROIT_CONSTATE:25269.2600:24556.9500,FACILITE_CAISSE:14777.5900:13230.2600,PREFINANCEMENT:115124.8900:35723.5700");
            assertThat(texte(st, "SELECT montant FROM commission WHERE libelle='COMMISSION SUR CAUTION T2 2026'")).isEqualTo("33116.2500");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE rapprochement_id=52")).isEqualTo("106627.03:0.00");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE rapprochement_id=52")).isEqualTo("4");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (11,15,26)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id IS NOT NULL AND trimestre_id IS NULL")).isEqualTo("3");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=106627.04 WHERE id=3716");
        }
        assertThatThrownBy(() -> migrer(url, "64")).hasStackTraceContaining("V64 : agios 58");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (11,15,26)")).isEqualTo("3");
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
        migrer(url, "63");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (52,7,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(58,7,106627.03,'PAYE','Intérêts débiteurs 2ème trimestre 2026','Intérêts débiteurs 2ème trimestre 2026','2026-07-02','2026-07-02','2026-06-30')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3716,58,7,52,106627.03,0,0,0,'AGIOS','Intérêts débiteurs 2ème trimestre 2026','Intérêts débiteurs 2ème trimestre 2026','2026-07-02','2026-07-02','2026-06-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(11,7,'FACILITE_CAISSE',2026,2,'2026-04-01','2026-06-30',67,91,13434.28,1343.31,14777.59,'CLOTURE'),"
                    + "(15,7,'PREFINANCEMENT',2026,2,'2026-04-01','2026-06-30',91,91,104659.13,10465.76,115124.89,'CLOTURE'),"
                    + "(26,7,'DROIT_CONSTATE',2026,2,'2026-04-01','2026-06-30',64,91,22971.88,2297.38,25269.26,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-04-01',7,-556221.97,556221.97,6,92.70,9.27,101.97,11,now(),0),"
                    + "('PREFINANCEMENT','2026-04-01',7,2671000,2671000,6,445.17,44.52,489.69,15,now(),0),"
                    + "('DROIT_CONSTATE','2026-04-27',7,-1309000,1309000,6,218.17,21.82,239.99,26,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
