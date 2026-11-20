package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios57CdmMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLAgiosEtRattacheLeJournalier() throws Exception {
        String url = preparerSource();
        migrer(url, "63");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=57"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:2:2026:47022.8400:47022.8300");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=57")).isEqualTo("-0.0100");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id=3680 AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit || ':' || tva_deductible || ':' || rapprochement_id FROM transaction WHERE id=3680")).isEqualTo("47022.83:0.00:49");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=14")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=57 AND trimestre_id IS NULL")).isEqualTo("2:47022.84");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=47022.84 WHERE id=3680");
        }
        assertThatThrownBy(() -> migrer(url, "63")).hasStackTraceContaining("V63 : agios 57");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=14")).isEqualTo("1");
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
        migrer(url, "62");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (49,4,0,'CLOTURE_DEFINITIVE','2026-07-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(57,4,47022.83,'PAYE','AGIOS AU 30/06/2026','AGIOS AU 30/06/2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3680,57,4,49,47022.83,0,0,0,'AGIOS','AGIOS AU 30/06/2026','AGIOS AU 30/06/2026','2026-07-01','2026-07-02','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(14,4,'PREFINANCEMENT',2026,2,'2026-04-01','2026-06-30',91,91,42747.96,4274.88,47022.84,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-04-01',4,1000000,1000000,4.85,100.00,10.00,110.00,14,now(),0),('PREFINANCEMENT','2026-06-30',4,2000000,2000000,4.85,200.00,20.00,46912.84,14,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
