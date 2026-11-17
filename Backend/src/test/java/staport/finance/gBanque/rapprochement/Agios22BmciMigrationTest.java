package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios22BmciMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLesTroisAgiosParRemboursementEtSupprimeLeCalculTrimestriel() throws Exception {
        String url = preparerSource();
        migrer(url, "40");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || annee || ':' || prefinancement_id || ':' || taux_annuel || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=10"))
                    .isEqualTo("PREFINANCEMENT:PAR_REMBOURSEMENT:2026:31:5.5000:34212.2100:37633.4300:39469.2000");
            assertThat(texte(st, "SELECT montant_calcule || ':' || montant_facture FROM agios WHERE id=109")).isEqualTo("13376.4300:13376.4500");
            assertThat(texte(st, "SELECT montant_calcule || ':' || montant_facture FROM agios WHERE id=22")).isEqualTo("8950.8700:8950.8600");
            assertThat(texte(st, "SELECT libelle FROM agios WHERE id=22"))
                    .isEqualTo("Agios préfinancement BMCI – remboursement du 16/03/2026 – GUERCIF-NADOR");
            assertThat(texte(st, "SELECT observation FROM agios WHERE id=22")).isEqualTo(
                    "Agios du remboursement de préfinancement du 16/03/2026 (2048512,49 DH, marché 04/2023/DRETLO – GUERCIF-NADOR, 26 jours du 19/02/2026 au 16/03/2026)");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("3");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE type_agios='PREFINANCEMENT'")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier")).isEqualTo("0");
            assertThat(texte(st, "SELECT mode_agios_prefinancement FROM banque WHERE id=3")).isEqualTo("PAR_REMBOURSEMENT");
            assertThat(texte(st, "SELECT mode_agios_prefinancement FROM banque WHERE id=4")).isEqualTo("TRIMESTRIEL");
        }
    }

    @Test
    void refuseUnCalculDivergentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE prefinancement SET date_valeur='2026-03-17' WHERE id=36");
        }
        assertThatThrownBy(() -> migrer(url, "40")).hasStackTraceContaining("V40 : calcul du remboursement 36 divergent");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE type_agios='PREFINANCEMENT'")).isEqualTo("3");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE type_agios IS NULL")).isEqualTo("2");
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
        migrer(url, "39");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES "
                    + "(3,now(),now(),'TEST3','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex')),"
                    + "(4,now(),now(),'TEST4','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                    + "VALUES (2, 3, true, now(), now(), 10000000.00, '04/2023/DRETLO', 'MO', 'GUERCIF-NADOR')");
            st.execute("INSERT INTO prefinancement(id,marche_id,type,status,montant,date_emission,date_operation,date_valeur,libelle,observation) VALUES "
                    + "(30,2,'REMBOURSEMENT','PAYE',2712418.13,'2025-12-19','2025-12-19','2025-12-19','L','O'),"
                    + "(31,2,'REMBOURSEMENT','PAYE',5461816.70,'2026-01-29','2026-01-29','2026-01-29','L','O'),"
                    + "(32,2,'DEBLOCAGE','PAYE',3979764.16,'2026-01-29','2026-01-29','2026-01-29','L','O'),"
                    + "(34,2,'REMBOURSEMENT','PAYE',3979764.15,'2026-03-12','2026-03-13','2026-02-18','L','O'),"
                    + "(35,2,'DEBLOCAGE','PAYE',2048512.50,'2026-02-18','2026-02-18','2026-02-18','L','O'),"
                    + "(36,2,'REMBOURSEMENT','PAYE',2048512.49,'2026-03-16','2026-03-18','2026-03-16','L','O')");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES "
                    + "(8,3,0,'CLOTURE_DEFINITIVE','2026-01-01',now(),now()),(18,3,0,'CLOTURE_DEFINITIVE','2026-03-01',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur,type_agios,periodicite,periode_numero,annee,montant_calcule,montant_facture) VALUES "
                    + "(10,3,39469.20,'PAYE','Frais d''utilisation Préfi 5461816.7','Frais d''utilisation Préfi 5461816.7','2026-01-29','2026-01-29','2026-01-29','PREFINANCEMENT','TRIMESTRIEL',4,2025,39469.20,39469.20)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(22,3,8950.86,'PAYE','AGIOS / UTILISATION PREFINANCEMENT','AGIOS / UTILISATION PREFINANCEMENT','2026-03-16','2026-03-18','2026-03-16'),"
                    + "(109,3,13376.45,'PAYE','AGIOS / UTILISATION PREFINANCEMENT','AGIOS / UTILISATION PREFINANCEMENT','2026-03-12','2026-03-13','2026-02-18')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(468,10,3,8,39469.20,0,3588.11,0,'AGIOS','Frais d''utilisation Préfi 5461816.7','Frais d''utilisation Préfi 5461816.7','2026-01-29','2026-01-29','2026-01-29'),"
                    + "(6084,109,3,18,13376.45,0,1216.04,0,'AGIOS','AGIOS / UTILISATION PREFINANCEMENT','AGIOS / UTILISATION PREFINANCEMENT','2026-03-12','2026-03-13','2026-02-18'),"
                    + "(1306,22,3,18,8950.86,0,813.71,0,'AGIOS','AGIOS / UTILISATION PREFINANCEMENT','AGIOS / UTILISATION PREFINANCEMENT','2026-03-16','2026-03-18','2026-03-16')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(77,3,'PREFINANCEMENT',2026,1,'2026-01-01','2026-03-31',90,90,45417.37,4541.67,49959.04,'OUVERT'),"
                    + "(31,3,'PREFINANCEMENT',2026,3,'2026-07-01','2026-09-30',0,92,0,0,0,'OUVERT'),"
                    + "(58,3,'PREFINANCEMENT',2026,4,'2026-10-01','2026-12-31',0,92,0,0,0,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-01-01',3,0,100,5.5,10,1,11,77,now(),0),('PREFINANCEMENT','2026-01-02',3,0,100,5.5,10,1,11,77,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
