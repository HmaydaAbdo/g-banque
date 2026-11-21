package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios112BpVentilationMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitSansChangerLeTotal() throws Exception {
        String url = preparerSource();
        migrer(url, "87");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=112"))
                    .isEqualTo("FACILITE_CAISSE:3:3636.6500:3664.1800:3636.6500");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || montant || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id<>112"))
                    .isEqualTo("DROIT_CONSTATE:3:68848.8100:72073.3500:68848.8100");
            assertThat(texte(st, "SELECT montant || ':' || operation || ':' || status FROM commission")).isEqualTo("77468.9400:CAUTION:PAYE");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) || ':' || count(*) FROM transaction WHERE rapprochement_id=70")).isEqualTo("149954.40:0.00:3");
            assertThat(texte(st, "SELECT id FROM transaction WHERE referent=112 AND transaction_source='AGIOS'")).isEqualTo("6143");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (21,35)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=112 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("112:3664.18");
            assertThat(texte(st, "SELECT sum(agios_ttc) FROM agios_journalier WHERE agios_id<>112 AND trimestre_id IS NULL")).isEqualTo("72073.35");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=70 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=149954.41 WHERE id=6143");
        }
        assertThatThrownBy(() -> migrer(url, "87")).hasStackTraceContaining("V87 : agios 112");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (21,35)")).isEqualTo("2");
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
        migrer(url, "86");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (70,7,0,'CLOTURE_DEFINITIVE','2026-10-02',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(112,7,149954.40,'PAYE','AGIOS / INTERETS DEBITEURS T3 2026','AGIOS / INTERETS DEBITEURS T3 2026','2026-10-02','2026-10-02','2026-09-30')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(6143,112,7,70,149954.40,0,0,0,'AGIOS','AGIOS / INTERETS DEBITEURS T3 2026','AGIOS / INTERETS DEBITEURS T3 2026','2026-10-02','2026-10-02','2026-09-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(21,7,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',20,92,3331.04,333.14,3664.18,'OUVERT'),"
                    + "(35,7,'DROIT_CONSTATE',2026,3,'2026-07-01','2026-09-30',41,92,65521.20,6552.15,72073.35,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',7,-1000000,1000000,5.75,100.00,10.00,110.00,21,now(),0),('FACILITE_CAISSE','2026-09-30',7,-2000000,2000000,5.75,200.00,20.00,3554.18,21,now(),0),"
                    + "('DROIT_CONSTATE','2026-07-01',7,1000000,1000000,5.75,100.00,10.00,110.00,35,now(),0),('DROIT_CONSTATE','2026-09-30',7,2000000,2000000,5.75,200.00,20.00,71963.35,35,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
