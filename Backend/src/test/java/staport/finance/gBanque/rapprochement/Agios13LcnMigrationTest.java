package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios13LcnMigrationTest extends AbstractMigrationTest {
    @Test
    void rattacheLAgiosExistantSansModifierLesTransactions() throws Exception {
        String url = preparer();
        migrer(url, "30");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || lcn_id FROM agios WHERE id=13")).isEqualTo("ESCOMPTE_LCN:PAR_LCN:272");
            assertThat(texte(st, "SELECT montant_calcule_ht FROM agios WHERE id=13")).isEqualTo("5086.0300");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=13")).isEqualTo("5594.6300");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=13")).isEqualTo("5600.1300");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE (id=825 AND credit=640200) OR (id=827 AND debit=5600.13)")).isEqualTo("2");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=13 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
            assertThatThrownBy(() -> st.execute("UPDATE agios SET taux_escompte=NULL WHERE id=13")).hasMessageContaining("ck_agios_reprise_complete");
        }
    }

    @Test
    void refuseUnDebitDifferentSansModifierLAgios() throws Exception {
        String url = preparer();
        try (var c = connexion(url); Statement st = c.createStatement()) { st.execute("UPDATE transaction SET debit=5600.14 WHERE id=827"); }
        assertThatThrownBy(() -> migrer(url, "30")).hasStackTraceContaining("transactions 825/827 divergents");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=13 AND type_agios IS NULL AND lcn_id IS NULL")).isEqualTo("1");
        }
    }

    private static String preparer() throws Exception {
        String url = baseJetable();
        migrer(url, "29");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (32,5,1,false,'2024-10-31','2025-10-31',5.2,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES (272,5,'27520',640200,'2026-02-25','2026-02-25','2026-04-20','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',32)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (13,5,0,'CLOTURE_DEFINITIVE','2026-02-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (13,5,5600.13,'PAYE','AGIOS','AGIOS','2026-02-25','2026-02-25','2026-02-25')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES (825,272,5,13,0,640200,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-02-25','2026-02-25','2026-02-25'),(827,13,5,13,5600.13,0,509.10,0,'AGIOS','AGIOS','AGIOS','2026-02-25','2026-02-25','2026-02-25')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
