package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios84SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitEnUnAgiosParLcnSansChangerLeTotal() throws Exception {
        String url = preparerSource();
        migrer(url, "74");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_annuel FROM agios WHERE id=84"))
                    .isEqualTo("ESCOMPTE_LCN:485:4338.5600:4772.4200:4807.7900:5.2000");
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_annuel FROM agios WHERE id<>84"))
                    .isEqualTo("ESCOMPTE_LCN:486:4561.5800:5017.7400:5053.1100:5.2000");
            assertThat(texte(st, "SELECT sum(montant_facture-montant_calcule) FROM agios")).isEqualTo("70.7400");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE transaction_source='AGIOS' AND rapprochement_id=61"))
                    .isEqualTo("9860.90:0.00");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.debit=a.montant AND t.libelle=a.libelle AND t.observation=a.observation AND t.rapprochement_id=61 AND t.date_valeur='2026-09-28'"))
                    .isEqualTo("2");
            assertThat(texte(st, "SELECT id FROM transaction WHERE referent=84 AND transaction_source='AGIOS'")).isEqualTo("5687");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=61 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET date_echeance='2026-12-16' WHERE id=485");
        }
        assertThatThrownBy(() -> migrer(url, "74")).hasStackTraceContaining("V74 : agios 84");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit FROM transaction WHERE id=5687")).isEqualTo("9860.90");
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
        migrer(url, "73");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM BANK','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (60,5,2,true,'2025-10-31','2026-10-31',5.2,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(485,5,'1222398',380204.55,'2026-09-28','2026-09-28','2026-12-15','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',60),"
                    + "(486,5,'1222399',375954.65,'2026-09-28','2026-09-28','2026-12-20','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',60)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (61,5,0,'CLOTURE_DEFINITIVE','2026-09-28',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (84,5,9860.90,'PAYE','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-09-28','2026-09-28','2026-09-28')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5684,485,5,61,0,380204.55,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-09-28','2026-09-28','2026-09-28'),"
                    + "(5685,486,5,61,0,375954.65,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-09-28','2026-09-28','2026-09-28'),"
                    + "(5687,84,5,61,9860.90,0,0,0,'AGIOS','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-09-28','2026-09-28','2026-09-28')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
