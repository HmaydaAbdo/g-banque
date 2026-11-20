package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios38ComplementMigrationTest extends AbstractMigrationTest {

    @Test
    void rattacheLeComplementAuPrincipalSansToucherALaTransaction() throws Exception {
        String url = preparerSource();
        migrer(url, "52");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || annee || ':' || coalesce(montant_calcule::text,'null') || ':' || montant_facture || ':' || agios_principal_id FROM agios WHERE id=38"))
                    .isEqualTo("FACILITE_CAISSE:1:2026:null:6.4100:37");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1878")).isEqualTo("6.41:0.58:28");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1878 AND t.libelle=a.libelle AND t.observation=a.observation")).isEqualTo("1");
            assertThat(texte(st, "SELECT (agios_principal_id IS NULL)::text FROM agios WHERE id=37")).isEqualTo("true");
        }
    }

    @Test
    void refuseUnComplementSansCalculeAvecPrincipalSurUneLigneNormale() throws Exception {
        String url = preparerSource();
        migrer(url, "52");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute("UPDATE agios SET montant_calcule=1 WHERE id=38")).hasMessageContaining("ck_agios_reprise_complete");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=6.42 WHERE id=1878");
        }
        assertThatThrownBy(() -> migrer(url, "52")).hasStackTraceContaining("V52 : agios 37");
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
        migrer(url, "51");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (5,now(),now(),'TEST','AGENCE','SAHAM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (28,5,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur,type_agios,periodicite,periode_numero,annee,montant_calcule,montant_facture) VALUES "
                    + "(37,5,18046.36,'PAYE','Agios facilité de caisse SAHAM – T1 2026','x','2026-04-01','2026-03-31','2026-04-01','FACILITE_CAISSE','TRIMESTRIEL',1,2026,18047.48,18046.36)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(38,5,6.41,'PAYE','INETRETS 1ER TRIMESTRE','INETRETS 1ER TRIMESTRE','2026-04-01','2026-03-31','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1877,37,5,28,18046.36,0,1640.58,0,'AGIOS','x','x','2026-04-01','2026-03-31','2026-04-01'),"
                    + "(1878,38,5,28,6.41,0,0.58,0,'AGIOS','INETRETS 1ER TRIMESTRE','INETRETS 1ER TRIMESTRE','2026-04-01','2026-03-31','2026-04-01')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
