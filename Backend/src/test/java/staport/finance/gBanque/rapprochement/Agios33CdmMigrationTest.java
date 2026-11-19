package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios33CdmMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "47");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=33"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:2:2026:16781.7700:16782.9800");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=33")).isEqualTo("1.2100");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=3678 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=3678")).isEqualTo("16782.98:0.00:49");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=9")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=33 AND trimestre_id IS NULL")).isEqualTo("2:16781.77");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=16782.99 WHERE id=3678");
        }
        assertThatThrownBy(() -> migrer(url, "47")).hasStackTraceContaining("V47 : agios 33");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=9")).isEqualTo("1");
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
        migrer(url, "46");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (49,4,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(33,4,16782.98,'PAYE','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3678,33,4,49,16782.98,0,0,0,'AGIOS','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(9,4,'FACILITE_CAISSE',2026,2,'2026-04-01','2026-06-30',48,91,15256.09,1525.68,16781.77,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-04-20',4,-37913.12,37913.12,5.75,6.06,0.61,6.67,9,now(),0),('FACILITE_CAISSE','2026-06-30',4,-3618673.31,3618673.31,5.75,15250.03,1525.07,16775.10,9,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
