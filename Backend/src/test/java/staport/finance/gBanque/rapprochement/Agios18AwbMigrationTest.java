package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios18AwbMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitEnUnAgiosParLcnSansChangerLeTotal() throws Exception {
        String url = preparerSource();
        migrer(url, "36");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=18"))
                    .isEqualTo("ESCOMPTE_LCN:281:3840.5200:4224.5700:4224.5700");
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id<>18"))
                    .isEqualTo("ESCOMPTE_LCN:282:2200.3300:2420.3600:2420.3600");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE montant_calcule=montant_facture")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE transaction_source='AGIOS' AND rapprochement_id=16"))
                    .isEqualTo("6644.93:604.08");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.debit=a.montant AND t.libelle=a.libelle AND t.observation=a.observation AND t.rapprochement_id=16 AND t.date_valeur='2026-03-10'"))
                    .isEqualTo("2");
            assertThat(texte(st, "SELECT id FROM transaction WHERE referent=18 AND transaction_source='AGIOS'")).isEqualTo("1118");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=16 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET date_echeance='2026-04-29' WHERE id=281");
        }
        assertThatThrownBy(() -> migrer(url, "36")).hasStackTraceContaining("V36 : agios 18");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit FROM transaction WHERE id=1118")).isEqualTo("6644.93");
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
        migrer(url, "35");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (7,1,2,true,'2024-10-31','2027-08-31',5.75,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(281,1,'9637783',480900,'2026-03-10','2026-03-10','2026-04-28','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',7),"
                    + "(282,1,'9637779',430500.20,'2026-03-10','2026-03-10','2026-04-10','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',7)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (16,1,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (18,1,6644.93,'PAYE','Agios / Remise a l''escompte','Agios / Remise a l''escompte','2026-03-10','2026-03-10','2026-03-10')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1115,281,1,16,0,480900,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-03-10','2026-03-10','2026-03-10'),"
                    + "(1116,282,1,16,0,430500.20,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-03-10','2026-03-10','2026-03-10'),"
                    + "(1118,18,1,16,6644.93,0,604.08,0,'AGIOS','Agios / Remise a l''escompte','Agios / Remise a l''escompte','2026-03-10','2026-03-10','2026-03-10')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
