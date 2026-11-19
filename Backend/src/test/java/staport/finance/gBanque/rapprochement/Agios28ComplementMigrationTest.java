package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios28ComplementMigrationTest extends AbstractMigrationTest {

    @Test
    void rattacheLeComplementAuPrincipalSansToucherALaTransaction() throws Exception {
        String url = preparerSource();
        migrer(url, "46");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || annee || ':' || coalesce(montant_calcule::text,'null') || ':' || montant_facture || ':' || agios_principal_id FROM agios WHERE id=28"))
                    .isEqualTo("FACILITE_CAISSE:1:2026:null:718.9800:27");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1788")).isEqualTo("718.98:65.36:25");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1788 AND t.libelle=a.libelle AND t.observation=a.observation")).isEqualTo("1");
            assertThat(texte(st, "SELECT (agios_principal_id IS NULL)::text FROM agios WHERE id=27")).isEqualTo("true");
        }
    }

    @Test
    void refuseUnComplementSansCalculeAvecPrincipalSurUneLigneNormale() throws Exception {
        String url = preparerSource();
        migrer(url, "46");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute("UPDATE agios SET montant_calcule=1 WHERE id=28")).hasMessageContaining("ck_agios_reprise_complete");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=718.99 WHERE id=1788");
        }
        assertThatThrownBy(() -> migrer(url, "46")).hasStackTraceContaining("V46 : agios 27");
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
        migrer(url, "45");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (25,1,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur,type_agios,periodicite,periode_numero,annee,montant_calcule,montant_facture) VALUES "
                    + "(27,1,118207.17,'PAYE','Agios facilité de caisse AWB – T1 2026','x','2026-04-08','2026-04-08','2026-04-01','FACILITE_CAISSE','TRIMESTRIEL',1,2026,122647.28,118207.17)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(28,1,718.98,'PAYE','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-01','2026-04-08','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1787,27,1,25,118207.17,0,10746.11,0,'AGIOS','x','x','2026-04-08','2026-04-08','2026-04-01'),"
                    + "(1788,28,1,25,718.98,0,65.36,0,'AGIOS','ARRETE DU 1ER TRIMESTRE 2026','ARRETE DU 1ER TRIMESTRE 2026','2026-04-01','2026-04-08','2026-04-01')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
