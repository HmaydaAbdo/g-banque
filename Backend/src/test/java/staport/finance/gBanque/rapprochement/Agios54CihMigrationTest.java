package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios54CihMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "61");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=54"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:2:2026:66286.3500:65602.8000");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=54")).isEqualTo("-683.5500");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=3663 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=3663")).isEqualTo("65602.80:0.00:43");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=27")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=54 AND trimestre_id IS NULL")).isEqualTo("2:66286.35");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=65602.81 WHERE id=3663");
        }
        assertThatThrownBy(() -> migrer(url, "61")).hasStackTraceContaining("V61 : agios 54");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=27")).isEqualTo("1");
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
        migrer(url, "60");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (43,8,0,'CLOTURE_DEFINITIVE','2026-06-30',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(54,8,65602.80,'PAYE','AGIOS 2 TRIMETSRE 2026','AGIOS 2 TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3663,54,8,43,65602.80,0,0,0,'AGIOS','AGIOS 2 TRIMETSRE 2026','AGIOS 2 TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(27,8,'DROIT_CONSTATE',2026,2,'2026-04-01','2026-06-30',60,91,60259.91,6026.44,66286.35,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-04-15',8,1000000,1000000,5.75,159.72,15.97,175.69,27,now(),0),('DROIT_CONSTATE','2026-06-30',8,2000000,2000000,5.75,319.44,31.94,66110.66,27,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
