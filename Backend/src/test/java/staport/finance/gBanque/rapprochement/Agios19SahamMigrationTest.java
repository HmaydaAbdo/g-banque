package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios19SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtClarifieLesLibellesDesEscomptesSaham() throws Exception {
        String url = preparerSource();
        migrer(url, "37");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_escompte FROM agios WHERE id=19"))
                    .isEqualTo("ESCOMPTE_LCN:279:1083.3300:1191.6600:1197.1600:5.2000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=19")).isEqualTo("5.5000");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=19")).isEqualTo("Agios escompte LCN n° 9164197 – SAHAM BANK");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=13")).isEqualTo("Agios escompte LCN n° 27520 – SAHAM BANK");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=14")).isEqualTo("Agios escompte LCN n° 27521 – SAHAM BANK");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.libelle=a.libelle AND t.observation=a.observation AND a.id IN (13,14,19)")).isEqualTo("3");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE (id=1152 AND debit=1197.16 AND tva_deductible=108.83) "
                    + "OR (id=827 AND debit=5600.13) OR (id=828 AND debit=6096.44)")).isEqualTo("3");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET montant=500001 WHERE id=279");
        }
        assertThatThrownBy(() -> migrer(url, "37")).hasStackTraceContaining("V37 : agios 19");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=19 AND type_agios IS NULL AND libelle='Agios / Escompte LCN '")).isEqualTo("1");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=13")).isEqualTo("ancien libellé");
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
        migrer(url, "36");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM BANK','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (32,5,2,false,'2024-10-31','2025-10-31',5.2,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(272,5,'27520',640200,'2026-02-25','2026-02-25','2026-04-20','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',32),"
                    + "(273,5,'27521',618300,'2026-02-25','2026-02-25','2026-04-25','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',32),"
                    + "(279,5,'9164197',500000,'2026-03-10','2026-03-10','2026-03-24','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',32)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (13,5,0,'CLOTURE_DEFINITIVE','2026-02-01',now(),now()),(19,5,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur,type_agios,periodicite,annee,lcn_id,taux_escompte,taux_tva_calcul,montant_calcule_ht,montant_calcule,montant_facture) VALUES "
                    + "(13,5,5600.13,'PAYE','ancien libellé','ancien libellé','2026-02-25','2026-02-25','2026-02-25','ESCOMPTE_LCN','PAR_LCN',2026,272,5.20,10,5086.03,5594.63,5600.13),"
                    + "(14,5,6096.44,'PAYE','ancien libellé','ancien libellé','2026-02-25','2026-02-25','2026-02-25','ESCOMPTE_LCN','PAR_LCN',2026,273,5.20,10,5358.60,5894.46,6096.44)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (19,5,1197.16,'PAYE','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-03-10','2026-03-10','2026-03-10')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1345,279,5,19,0,500000,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-03-10','2026-03-10','2026-03-10'),"
                    + "(827,13,5,13,5600.13,0,509.10,0,'AGIOS','ancien libellé','ancien libellé','2026-02-25','2026-02-25','2026-02-25'),"
                    + "(828,14,5,13,6096.44,0,554.22,0,'AGIOS','ancien libellé','ancien libellé','2026-02-25','2026-02-25','2026-02-25'),"
                    + "(1152,19,5,19,1197.16,0,108.83,0,'AGIOS','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-03-10','2026-03-10','2026-03-10')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
