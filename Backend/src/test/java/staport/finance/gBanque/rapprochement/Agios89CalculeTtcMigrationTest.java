package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

class Agios89CalculeTtcMigrationTest extends AbstractMigrationTest {

    @Test
    void calculeTtcDesAgiosIndividuelsEtCreationDesAgiosDesLcn275Et276() throws Exception {
        String url = preparerSource();
        migrer(url, "89");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT montant_calcule || ':' || taux_tva_calcul || ':' || montant FROM agios WHERE id=121"))
                    .as("LCN prévue existante : calculé TTC à 10 %").isEqualTo("5505.9700:10.0000:5505.9700");
            assertThat(texte(st, "SELECT status || '|' || type_agios || '|' || periodicite || '|' || taux_annuel || '|' || montant_calcule_ht || '|' || montant_calcule || '|' || taux_tva_calcul || '|' || coalesce(montant_facture::text,'null') FROM agios WHERE lcn_id=275"))
                    .isEqualTo("PREVU|ESCOMPTE_LCN|PAR_LCN|5.7500|1793.0800|1972.3900|10.0000|null");
            assertThat(texte(st, "SELECT date_emission = current_date FROM agios WHERE lcn_id=275")).as("date d'émission = création").isEqualTo("t");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE lcn_id=276")).isEqualTo("Agios escompte LCN n° 9637781 – AWB");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE lcn_id IN (275,276)")).isEqualTo("2");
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
        migrer(url, "88");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,actif,date_depart,date_fin,taux,banque_id,date_creation,date_modification,nature_ligne_id) VALUES (7,true,'2026-01-01','2027-12-31',5.75,1,now(),now(),1)");
            st.execute("INSERT INTO lcns(id,date_echeance,date_emission,date_valeur,montant,banque_id,ligne_fonctionnelle_id,beneficiaire,libelle,nature_lcn,numero,observation,statut,type) VALUES "
                    + "(275,'2026-03-30','2026-02-25','2026-02-27',350820.50,1,7,'B','L','ESCOMPTE','9637778','O','REGLE','ENCAISSEMENT'),"
                    + "(276,'2026-04-23','2026-02-25','2026-02-27',520250.00,1,7,'B','L','ESCOMPTE','9637781','O','REGLE','ENCAISSEMENT'),"
                    + "(516,'2026-12-26','2026-11-04','2026-11-04',100000.00,1,7,'B','L','ESCOMPTE','1222444','O','REGLE','ENCAISSEMENT')");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,type_agios,periodicite,annee,lcn_id,taux_annuel,montant_calcule_ht) VALUES "
                    + "(121,1,5005.43,'PREVU','Agios LCN 516','Agios LCN 516','ESCOMPTE_LCN','PAR_LCN',2026,516,5.75,5005.43)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
