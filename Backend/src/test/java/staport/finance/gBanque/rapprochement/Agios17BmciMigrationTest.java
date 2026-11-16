package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios17BmciMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLaFacilitéDeCaisseEtRattacheLeDetailJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "35");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee FROM agios WHERE id=17"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:1:2026");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=17")).isEqualTo("11670.0700");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=17")).isEqualTo("11670.0800");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=17")).isEqualTo("0.0100");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=17")).isEqualTo("Agios facilité de caisse BMCI – T1 2026");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1719 AND t.libelle=a.libelle AND t.observation=a.observation")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id=1719 AND debit=11670.08 AND tva_deductible=1060.92 AND date_operations='2026-03-31' AND date_valeur='2026-04-01' AND rapprochement_id=31")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=2")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id=17 AND trimestre_id IS NULL")).isEqualTo("2");
        }
    }

    @Test
    void refuseUnCalculDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios_trimestriel SET total_agios_ttc=11670.08 WHERE id=2");
        }
        assertThatThrownBy(() -> migrer(url, "35")).hasStackTraceContaining("état source agios 17");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=17 AND type_agios IS NULL AND libelle='Agios du mois 03-2026'")).isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=2")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneTransactionAbsente() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("DELETE FROM transaction WHERE id=1719");
        }
        assertThatThrownBy(() -> migrer(url, "35")).hasStackTraceContaining("état source agios 17");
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
        migrer(url, "34");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (31,3,123.45,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (17,3,11670.08,'PAYE','Agios du mois 03-2026','Agios du mois 03-2026','2026-03-31','2026-03-31','2026-04-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES (1719,17,3,31,11670.08,0,1060.92,0,'AGIOS','Agios du mois 03-2026','Agios du mois 03-2026','2026-03-31','2026-03-31','2026-04-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES (2,3,'FACILITE_CAISSE',2026,1,'2026-01-01','2026-03-31',25,90,10609.16,1060.91,11670.07,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-01-01',3,-100,100,5.75,5000,500,5500,2,now(),0),('FACILITE_CAISSE','2026-01-02',3,-100,100,5.75,5609.16,560.91,6170.07,2,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
