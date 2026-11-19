package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios25CihMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "42");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=25"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:1:2026:40111.1900:40111.1500");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=25")).isEqualTo("-0.0400");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1695 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1695")).isEqualTo("40111.15:3646.47:22");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=6")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=25 AND trimestre_id IS NULL")).isEqualTo("2:40111.19");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=40111.16 WHERE id=1695");
        }
        assertThatThrownBy(() -> migrer(url, "42")).hasStackTraceContaining("V42 : agios 25");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=6")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE type_agios IS NULL")).isEqualTo("1");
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
        migrer(url, "41");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (22,8,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(25,8,40111.15,'PAYE','Agios / 1er trimestre 2026','Agios / 1er trimestre 2026','2026-03-31','2026-03-31','2026-03-31')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1695,25,8,22,40111.15,0,3646.47,0,'AGIOS','Agios / 1er trimestre 2026','Agios / 1er trimestre 2026','2026-03-31','2026-03-31','2026-03-31')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(6,8,'FACILITE_CAISSE',2026,1,'2026-01-01','2026-03-31',56,90,36464.72,3646.47,40111.19,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-01-02',8,0,1000000,5.6,18000.00,1800.00,19800.00,6,now(),0),('FACILITE_CAISSE','2026-01-03',8,0,1000000,5.6,18464.72,1846.47,20311.19,6,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
