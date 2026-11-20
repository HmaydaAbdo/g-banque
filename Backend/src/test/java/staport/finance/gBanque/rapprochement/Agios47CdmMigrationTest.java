package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios47CdmMigrationTestMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "55");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=47"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:2:2026:5242.4400:7863.6500");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=47")).isEqualTo("2621.2100");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=3679 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=3679")).isEqualTo("7863.65:0.00:49");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=23")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=47 AND trimestre_id IS NULL")).isEqualTo("2:5242.44");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=7863.66 WHERE id=3679");
        }
        assertThatThrownBy(() -> migrer(url, "55")).hasStackTraceContaining("V55 : agios 47");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=23")).isEqualTo("1");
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
        migrer(url, "54");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (49,4,0,'CLOTURE_DEFINITIVE','2026-04-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(47,4,7863.65,'PAYE','AGIOS AU 30/06/2026','AGIOS AU 30/06/2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3679,47,4,49,7863.65,0,0,0,'AGIOS','AGIOS AU 30/06/2026','AGIOS AU 30/06/2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(23,4,'DROIT_CONSTATE',2026,2,'2026-04-01','2026-06-30',6,91,4765.86,476.58,5242.44,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-06-25',4,4973056.42,4973056.42,5.75,794.31,79.43,873.74,23,now(),0),('DROIT_CONSTATE','2026-06-30',4,4973056.42,4973056.42,5.75,3971.55,397.15,4368.70,23,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
