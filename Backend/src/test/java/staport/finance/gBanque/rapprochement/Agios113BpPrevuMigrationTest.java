package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios113BpPrevuMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosPrevuEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "85");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT status || ':' || type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant || ':' || montant_calcule || ':' || coalesce(montant_facture::text,'null') FROM agios WHERE id=113"))
                    .isEqualTo("PREVU:PREFINANCEMENT:TRIMESTRIEL:3:2026:363017.2100:363017.2100:null");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=42")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=113 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("113:2:363017.21");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent=113")).isEqualTo("0");
        }
    }

    @Test
    void accepteUnPrevuDejaCorrigeAuMontantCible() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios SET montant=363017.21 WHERE id=113");
        }
        migrer(url, "85");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || montant || ':' || montant_calcule FROM agios WHERE id=113"))
                    .isEqualTo("PREFINANCEMENT:363017.2100:363017.2100");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=42")).isEqualTo("0");
        }
    }

    @Test
    void refuseUnPrevuDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios SET montant=283075.44 WHERE id=113");
        }
        assertThatThrownBy(() -> migrer(url, "85")).hasStackTraceContaining("V85 : agios 113");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=42")).isEqualTo("1");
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
        migrer(url, "84");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(113,7,283075.43,'PREVU','COMPLEMENT / AGIOS T3 2026','COMPLEMENT / AGIOS T3 2026','2026-09-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(42,7,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',92,92,330015.22,33001.99,363017.21,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-07-01',7,1000000,1000000,4.85,100.00,10.00,110.00,42,now(),0),('PREFINANCEMENT','2026-09-30',7,2000000,2000000,4.85,200.00,20.00,362907.21,42,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
