package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios21CihMigrationTest extends AbstractMigrationTest {

    @Test
    void fusionneLesDeuxAgiosEtLesDeuxTransactionsSansChangerLeTotal() throws Exception {
        String url = preparerSource();
        migrer(url, "39");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=21"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:1:2026:101123.9800:101781.6400");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=21")).isEqualTo("657.6600");
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE transaction_source='AGIOS'")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1591")).isEqualTo("101781.64:9252.87:22");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1591 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=83")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=21 AND trimestre_id IS NULL")).isEqualTo("2:101123.98");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=3442.49 WHERE id=1590");
        }
        assertThatThrownBy(() -> migrer(url, "39")).hasStackTraceContaining("V39 : agios 21/23");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("2");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=83")).isEqualTo("1");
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
        migrer(url, "38");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (22,8,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(21,8,98339.16,'PAYE','AGIOS 1ER TRIMESTRE','ARRETES','2026-03-30','2026-03-30','2026-03-30'),"
                    + "(23,8,3442.48,'PAYE','AGIOS 1ER TRIMESTRE','AGIOS 1ER TRIMESTRE','2026-03-30','2026-03-30','2026-03-30')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1591,21,8,22,98339.16,0,8939.92,0,'AGIOS','AGIOS 1ER TRIMESTRE','ARRETES','2026-03-30','2026-03-30','2026-03-30'),"
                    + "(1590,23,8,22,3442.48,0,312.95,0,'AGIOS','AGIOS 1ER TRIMESTRE','AGIOS 1ER TRIMESTRE','2026-03-30','2026-03-30','2026-03-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(83,8,'PREFINANCEMENT',2026,1,'2026-01-01','2026-03-31',90,90,91930.66,9193.32,101123.98,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-01-01',8,0,100,5.6,89398.80,8939.88,98338.68,83,now(),0),('PREFINANCEMENT','2026-01-02',8,0,100,5.6,2531.86,253.44,2785.30,83,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
