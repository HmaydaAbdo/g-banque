package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios33JournalierMigrationTest extends AbstractMigrationTest {

    @Test
    void rattacheLesLignesAuxAgiosEtSupprimeLesPeriodes() throws Exception {
        String url = preparer("144590.56");
        migrer(url, "33");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (69,70)")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id=12 AND trimestre_id IS NULL")).isEqualTo("2");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id=15 AND trimestre_id IS NULL")).isEqualTo("1");
            assertThat(texte(st, "SELECT sum(agios_ttc) FROM agios_journalier")).isEqualTo("315.00");
            assertThatThrownBy(() -> st.execute("UPDATE agios_journalier SET trimestre_id=1 WHERE agios_id=12"))
                    .hasMessageContaining("ck_agios_journalier_un_seul_parent");
        }
    }

    @Test
    void refuseUnFactureDifferentSansRienModifier() throws Exception {
        String url = preparer("144590.57");
        assertThatThrownBy(() -> migrer(url, "33")).hasStackTraceContaining("V33 : agios 15 ou calcul 70 divergent");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (69,70)")).isEqualTo("2");
        }
    }

    @Test
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier")).isEqualTo("0");
        }
    }

    private static String preparer(String montantAgios15) throws Exception {
        String url = baseJetable();
        migrer(url, "32");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (3,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,type_agios,periodicite,periode_numero,annee,montant_facture,montant_calcule) VALUES "
                    + "(12,3,150330.11,'PAYE','F','F','FACTORING','MENSUEL',1,2026,150330.11,157127.70),"
                    + "(15,3," + montantAgios15 + ",'PAYE','F','F','FACTORING','MENSUEL',2,2026," + montantAgios15 + ",143408.06)");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(69,3,'FACTORING',2026,1,'2026-01-01','2026-01-31',31,31,1,1,1,'OUVERT'),"
                    + "(70,3,'FACTORING',2026,2,'2026-02-01','2026-02-28',28,28,1,1,1,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACTORING','2026-01-01',3,0,0,5.5,100,10,110,69,now(),0),('FACTORING','2026-01-02',3,0,0,5.5,100,10,110,69,now(),0),"
                    + "('FACTORING','2026-02-01',3,0,0,5.5,86.36,8.64,95,70,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
