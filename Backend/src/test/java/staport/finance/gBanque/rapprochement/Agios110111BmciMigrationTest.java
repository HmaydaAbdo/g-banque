package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios110111BmciMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesDeuxAgiosEtRattacheLesJournaliers() throws Exception {
        String url = preparerSource();
        migrer(url, "80");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=110"))
                    .isEqualTo("FACTORING:MENSUEL:9:248863.6300:253727.9600");
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=111"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:3:23251.3300:23251.2900");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=110")).isEqualTo("4864.3300");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=111")).isEqualTo("-0.0400");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (110,111) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (6117,6122)")).isEqualTo("276979.25:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (18,37)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=110 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("110:248863.63");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=111 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("111:23251.33");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=23251.30 WHERE id=6122");
        }
        assertThatThrownBy(() -> migrer(url, "80")).hasStackTraceContaining("V80 : agios 110 et 111");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (18,37)")).isEqualTo("2");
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
        migrer(url, "79");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (74,3,0,'CLOTURE_PROVISOIRE','2026-10-02',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(110,3,253727.96,'PAYE','AGIOS UTILISATION LIGNE ASMN FACTORING MOIS 09/2026','AGIOS UTILISATION LIGNE ASMN FACTORING MOIS 09/2026','2026-10-01','2026-10-02','2026-10-01'),"
                    + "(111,3,23251.29,'PAYE','AGIOS COMPTES 3 EME TRIMESTRE','AGIOS COMPTES 3 EME TRIMESTRE 2026','2026-10-01','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(6117,110,3,74,253727.96,0,0,0,'AGIOS','AGIOS UTILISATION LIGNE ASMN FACTORING MOIS 09/2026','AGIOS UTILISATION LIGNE ASMN FACTORING MOIS 09/2026','2026-10-01','2026-10-02','2026-10-01'),"
                    + "(6122,111,3,74,23251.29,0,0,0,'AGIOS','AGIOS COMPTES 3 EME TRIMESTRE','AGIOS COMPTES 3 EME TRIMESTRE 2026','2026-10-01','2026-09-30','2026-10-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(18,3,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',15,92,21137.54,2113.79,23251.33,'OUVERT'),"
                    + "(37,3,'FACTORING',2026,9,'2026-09-01','2026-09-30',30,30,226239.60,22624.03,248863.63,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-07-01',3,-1000000,1000000,5.75,100.00,10.00,110.00,18,now(),0),('FACILITE_CAISSE','2026-09-30',3,-2000000,2000000,5.75,200.00,20.00,23141.33,18,now(),0),"
                    + "('FACTORING','2026-09-01',3,22621117.22,22621117.22,5.5,100.00,10.00,110.00,37,now(),0),('FACTORING','2026-09-30',3,57478153.48,57478153.48,5.5,200.00,20.00,248753.63,37,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
