package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios121AwbLcnPrevuMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLAgiosPrevuEnUnAgiosParLcn() throws Exception {
        String url = preparerSource();
        migrer(url, "84");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT status || ':' || type_agios || ':' || periodicite || ':' || annee || ':' || montant || ':' || montant_calcule_ht || ':' || taux_annuel || ':' || coalesce(montant_facture::text,'null') || ':' || coalesce(montant_calcule::text,'null') FROM agios WHERE lcn_id=516"))
                    .isEqualTo("PREVU:ESCOMPTE_LCN:PAR_LCN:2026:5005.4300:5005.4300:5.7500:null:null");
            assertThat(texte(st, "SELECT montant || ':' || montant_calcule_ht FROM agios WHERE lcn_id=517")).isEqualTo("4809.7700:4809.7700");
            assertThat(texte(st, "SELECT montant || ':' || montant_calcule_ht FROM agios WHERE lcn_id=518")).isEqualTo("4726.3700:4726.3700");
            assertThat(texte(st, "SELECT id FROM agios WHERE lcn_id=516")).isEqualTo("121");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE type_agios='ESCOMPTE_LCN' AND status='PREVU' AND banque_id=1 AND date_emission='2026-11-04' AND date_operation IS NULL")).isEqualTo("3");
            assertThat(texte(st, "SELECT sum(montant_calcule_ht) FROM agios")).isEqualTo("14541.5700");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE transaction_source='AGIOS'")).isEqualTo("0");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET date_echeance='2026-12-21' WHERE id=518");
        }
        assertThatThrownBy(() -> migrer(url, "84")).hasStackTraceContaining("V84 : agios 121");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT montant FROM agios WHERE id=121")).isEqualTo("15995.7100");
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
        migrer(url, "83");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (7,1,2,true,'2024-10-31','2027-08-31',5.75,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(516,1,'12222444',591290.04,'2026-11-02','2026-11-04','2026-12-26','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',7),"
                    + "(517,1,'1222445',579102.40,'2026-11-02','2026-11-04','2026-12-25','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',7),"
                    + "(518,1,'1222446',629600.27,'2026-11-02','2026-11-04','2026-12-20','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',7)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(121,1,15995.71,'PREVU','AGIOS / ESCOMPTE LCN ','AGIOS / ESCOMPTE LCN ','2026-11-04')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
