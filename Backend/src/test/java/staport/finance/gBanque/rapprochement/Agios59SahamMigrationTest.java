package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios59SahamMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtLeLieALaLcn() throws Exception {
        String url = preparerSource();
        migrer(url, "65");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_annuel FROM agios WHERE id=59"))
                    .isEqualTo("ESCOMPTE_LCN:384:8088.8900:8897.7800:8903.2800:5.2000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=59")).isEqualTo("5.5000");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=59")).isEqualTo("Agios escompte LCN n° 3274985 – SAHAM BANK");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.libelle=a.libelle AND t.observation=a.observation AND a.id=59 AND t.debit=8903.28 AND t.tva_deductible=0.00")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET montant=500001 WHERE id=384");
        }
        assertThatThrownBy(() -> migrer(url, "65")).hasStackTraceContaining("V65 : agios 59");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=59 AND type_agios IS NULL")).isEqualTo("1");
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
        migrer(url, "64");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM BANK','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (60,5,2,true,'2025-10-31','2026-10-31',5.2,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(384,5,'3274985',500000,'2026-06-25','2026-07-02','2026-10-21','STAPORT','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',60)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (50,5,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(59,5,8903.28,'PAYE','AGIOS SUR ESCOMPTE LCN°3274985 AWB','AGIOS SUR ESCOMPTE LCN°3274985 AWB','2026-07-02','2026-07-02','2026-07-02')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3758,384,5,50,0,500000,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-07-02','2026-07-02','2026-07-02'),"
                    + "(3739,59,5,50,8903.28,0,0,0,'AGIOS','AGIOS SUR ESCOMPTE LCN°3274985 AWB','AGIOS SUR ESCOMPTE LCN°3274985 AWB','2026-07-02','2026-07-02','2026-07-02')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
