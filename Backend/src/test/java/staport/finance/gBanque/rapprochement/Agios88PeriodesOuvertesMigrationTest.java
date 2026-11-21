package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

class Agios88PeriodesOuvertesMigrationTest extends AbstractMigrationTest {

    @Test
    void transformeLesPeriodesOuvertesEnAgiosPrevus() throws Exception {
        String url = preparerSource();
        migrer(url, "88");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT status || '|' || libelle || '|' || observation || '|' || periodicite || '|' || periode_numero || '|' || annee || '|' || montant || '|' || montant_calcule || '|' || coalesce(montant_facture::text,'null') FROM agios WHERE type_agios='DROIT_CONSTATE'"))
                    .isEqualTo("PREVU|AGIOS / DROITS CONSTATÉS T4 2026|AGIOS / DROITS CONSTATÉS T4 2026|TRIMESTRIEL|4|2026|150.0000|150.0000|null");
            assertThat(texte(st, "SELECT libelle || '|' || periodicite || '|' || periode_numero FROM agios WHERE type_agios='FACTORING'"))
                    .isEqualTo("AGIOS / FACTORING 11/2026|MENSUEL|11");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id IS NOT NULL AND trimestre_id IS NULL")).isEqualTo("3");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE statut='OUVERT'")).as("périodes ouvertes converties ou vides supprimées").isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE statut='CLOTURE'")).as("période clôturée intacte").isEqualTo("1");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE trimestre_id IS NOT NULL")).isEqualTo("1");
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

    /**
     * Quatre périodes ouvertes : droits constatés T4 (150 DH, 2 lignes), factoring novembre (200 DH, 1 ligne),
     * préfinancement T4 vide, facilité de caisse T4 déjà portée par un agios (laissée telle quelle) ; plus une période clôturée.
     */
    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "87");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (7,now(),now(),'TEST','AGENCE','BP','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(1,7,'DROIT_CONSTATE',2026,4,'2026-10-01','2026-12-31',2,92,136.36,13.64,150.00,'OUVERT'),"
                    + "(2,7,'FACTORING',2026,11,'2026-11-01','2026-11-30',1,30,181.82,18.18,200.00,'OUVERT'),"
                    + "(3,7,'PREFINANCEMENT',2026,4,'2026-10-01','2026-12-31',0,92,0,0,0,'OUVERT'),"
                    + "(4,7,'FACILITE_CAISSE',2026,4,'2026-10-01','2026-12-31',1,92,10,1,11,'OUVERT'),"
                    + "(5,7,'FACILITE_CAISSE',2026,3,'2026-07-01','2026-09-30',1,92,10,1,11,'CLOTURE')");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,type_agios,periodicite,periode_numero,annee,montant_calcule) VALUES "
                    + "(900,7,11,'PREVU','FC T4','FC T4','FACILITE_CAISSE','TRIMESTRIEL',4,2026,11)");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('DROIT_CONSTATE','2026-10-01',7,1000,1000,4.85,60,6,66,1,now(),0),"
                    + "('DROIT_CONSTATE','2026-10-02',7,1000,1000,4.85,76.36,7.64,84,1,now(),0),"
                    + "('FACTORING','2026-11-01',7,1000,1000,4.85,181.82,18.18,200,2,now(),0),"
                    + "('FACILITE_CAISSE','2026-09-01',7,1000,1000,4.85,10,1,11,5,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
