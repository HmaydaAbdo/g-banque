package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios49ComplementMigrationTest extends AbstractMigrationTest {

    @Test
    void rattacheLeComplementAuPrincipalSansToucherALaTransaction() throws Exception {
        String url = preparerSource();
        migrer(url, "57");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || annee || ':' || coalesce(montant_calcule::text,'null') || ':' || montant_facture || ':' || agios_principal_id FROM agios WHERE id=49"))
                    .isEqualTo("FACILITE_CAISSE:1:2026:null:5.3400:48");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=2191")).isEqualTo("5.34:0.49:32");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=2191 AND t.libelle=a.libelle AND t.observation=a.observation")).isEqualTo("1");
            assertThat(texte(st, "SELECT (agios_principal_id IS NULL)::text FROM agios WHERE id=48")).isEqualTo("true");
        }
    }

    @Test
    void refuseUnComplementSansCalculeAvecPrincipalSurUneLigneNormale() throws Exception {
        String url = preparerSource();
        migrer(url, "57");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThatThrownBy(() -> st.execute("UPDATE agios SET montant_calcule=1 WHERE id=49")).hasMessageContaining("ck_agios_reprise_complete");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=5.35 WHERE id=2191");
        }
        assertThatThrownBy(() -> migrer(url, "57")).hasStackTraceContaining("V57 : agios 48");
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
        migrer(url, "56");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (32,4,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur,type_agios,periodicite,periode_numero,annee,montant_calcule,montant_facture) VALUES "
                    + "(48,4,19941.28,'PAYE','Agios facilité de caisse CDM – T1 2026','x','2026-04-01','2026-04-01','2026-04-01','FACILITE_CAISSE','TRIMESTRIEL',1,2026,20174.18,19941.28)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(49,4,5.34,'PAYE','AGIOS ET FRAIS AU 31/03/2026','AGIOS ET FRAIS AU 31/03/2026','2026-04-01','2026-04-01','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(2190,48,4,32,19941.28,0,1812.84,0,'AGIOS','x','x','2026-04-01','2026-04-01','2026-04-01'),"
                    + "(2191,49,4,32,5.34,0,0.49,0,'AGIOS','AGIOS ET FRAIS AU 31/03/2026','AGIOS ET FRAIS AU 31/03/2026','2026-04-01','2026-04-01','2026-04-01')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
