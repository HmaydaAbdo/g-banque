package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-25 : un complément d'agios peut compléter tout agios calculé (factoring, LCN, remboursement compris). */
class Agios92ComplementTousTypesMigrationTest extends AbstractMigrationTest {

    private static final String ENTETE = "INSERT INTO agios(id,banque_id,status,libelle,observation,date_emission,type_agios,periodicite,"
            + "periode_numero,annee,montant_facture,agios_principal_id) VALUES ";

    @Test
    void avantV92LaContrainteRefuseUnComplementDeFactoring() throws Exception {
        String url = preparerSource("91");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute(ENTETE + "(20,1,'PREVU','C','C','2026-11-20','FACTORING','MENSUEL',10,2026,10.00,2)"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("ck_agios_reprise_complete");
        }
    }

    @Test
    void acceptentLesComplementsDeTousLesTypesApresV92() throws Exception {
        String url = preparerSource("91");
        migrer(url, "92");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute(ENTETE + "(20,1,'PREVU','C','C','2026-11-20','FACILITE_CAISSE','TRIMESTRIEL',3,2026,10.00,2),"
                    + "(21,1,'PREVU','C','C','2026-11-20','FACTORING','MENSUEL',10,2026,10.00,2),"
                    + "(22,1,'PREVU','C','C','2026-11-20','ESCOMPTE_LCN','PAR_LCN',NULL,2026,10.00,2),"
                    + "(23,1,'PREVU','C','C','2026-11-20','PREFINANCEMENT','PAR_REMBOURSEMENT',NULL,2026,10.00,2)");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE agios_principal_id IS NOT NULL")).isEqualTo("4");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id = 2")).as("lignes existantes inchangées").isEqualTo("1");
        }
    }

    @Test
    void refuseUnComplementIncoherent() throws Exception {
        String url = preparerSource("91");
        migrer(url, "92");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute(ENTETE + "(30,1,'PREVU','C','C','2026-11-20','FACTORING','TRIMESTRIEL',3,2026,10.00,2)"))
                    .as("factoring en trimestriel").isInstanceOf(SQLException.class).hasMessageContaining("ck_agios_reprise_complete");
            assertThatThrownBy(() -> st.execute(ENTETE + "(31,1,'PREVU','C','C','2026-11-20','ESCOMPTE_LCN','PAR_LCN',2,2026,10.00,2)"))
                    .as("LCN avec un numéro de période").isInstanceOf(SQLException.class).hasMessageContaining("ck_agios_reprise_complete");
            assertThatThrownBy(() -> st.execute(ENTETE + "(32,1,'PREVU','C','C','2026-11-20','FACILITE_CAISSE','TRIMESTRIEL',3,2026,NULL,2)"))
                    .as("complément sans facturé").isInstanceOf(SQLException.class).hasMessageContaining("ck_agios_reprise_complete");
            assertThatThrownBy(() -> st.execute(ENTETE + "(33,1,'PREVU','C','C','2026-11-20',NULL,NULL,NULL,2026,10.00,2)"))
                    .as("complément sans type").isInstanceOf(SQLException.class).hasMessageContaining("ck_agios_reprise_complete");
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

    private static String preparerSource(String version) throws Exception {
        String url = baseJetable();
        migrer(url, version);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) "
                    + "VALUES (1,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,status,libelle,observation,date_emission,type_agios,periodicite,periode_numero,annee,"
                    + "montant_calcule,montant_facture) VALUES (2,1,'PAYE','Principal','Principal','2026-09-30','FACILITE_CAISSE','TRIMESTRIEL',3,2026,900.00,1000.00)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
