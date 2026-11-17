package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios24CihMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "41");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=24"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:1:2026:10701.1500:9987.6600");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=24")).isEqualTo("-713.4900");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=1592 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=1592")).isEqualTo("9987.66:907.97:22");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=68")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=24 AND trimestre_id IS NULL")).isEqualTo("2:10701.15");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=9987.67 WHERE id=1592");
        }
        assertThatThrownBy(() -> migrer(url, "41")).hasStackTraceContaining("V41 : agios 24");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=68")).isEqualTo("1");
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
        migrer(url, "40");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (22,8,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(24,8,9987.66,'PAYE','AGIOS 1ER TRIMESTRE','AGIOS 1ER TRIMESTRE','2026-03-31','2026-03-31','2026-03-31')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(1592,24,8,22,9987.66,0,907.97,0,'AGIOS','AGIOS 1ER TRIMESTRE','AGIOS 1ER TRIMESTRE','2026-03-31','2026-03-31','2026-03-31')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(68,8,'DROIT_CONSTATE',2026,1,'2026-01-01','2026-03-31',15,90,9728.25,972.90,10701.15,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-03-17',8,0,4169245.14,5.6,648.55,64.86,713.41,68,now(),0),('DROIT_CONSTATE','2026-03-18',8,0,4169245.14,5.6,9079.70,908.04,9987.74,68,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
