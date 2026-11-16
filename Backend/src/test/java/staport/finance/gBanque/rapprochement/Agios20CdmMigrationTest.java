package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios20CdmMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosSansModifierLaTransaction() throws Exception {
        String url = preparerSource();
        migrer(url, "38");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_escompte FROM agios WHERE id=20"))
                    .isEqualTo("ESCOMPTE_LCN:289:3295.7400:3625.3100:3845.0300:5.5000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=20")).isEqualTo("219.7200");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=20")).isEqualTo("Agios escompte LCN n° BA9164194 – CDM");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=2212 AND t.libelle=a.libelle AND t.observation=a.observation "
                    + "AND t.debit=3845.03 AND t.tva_deductible=349.55 AND t.date_operations='2026-03-17' AND t.date_valeur='2026-03-17' AND t.rapprochement_id=32")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET date_echeance='2026-04-20' WHERE id=289");
        }
        assertThatThrownBy(() -> migrer(url, "38")).hasStackTraceContaining("V38 : agios 20");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=20 AND type_agios IS NULL AND libelle='AGIOS / ESCOMPTE LCN'")).isEqualTo("1");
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
        migrer(url, "37");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (13,4,2,true,'2024-06-30','2027-07-30',5.5,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(289,4,'BA9164194',653700,'2026-03-11','2026-03-18','2026-04-19','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',13)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (24,4,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now()),(32,4,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (20,4,3845.03,'PAYE','AGIOS / ESCOMPTE LCN','AGIOS / ESCOMPTE LCN','2026-04-01','2026-03-17','2026-03-17')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1709,289,4,24,0,653700,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-04-19','2026-03-17','2026-03-18'),"
                    + "(2212,20,4,32,3845.03,0,349.55,0,'AGIOS','AGIOS / ESCOMPTE LCN','AGIOS / ESCOMPTE LCN','2026-04-01','2026-03-17','2026-03-17')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
