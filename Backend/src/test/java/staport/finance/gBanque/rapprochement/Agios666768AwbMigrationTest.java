package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios666768AwbMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLaFacilitePuisFusionneLesDeuxDroitsConstates() throws Exception {
        String url = preparerSource();
        migrer(url, "70");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=66"))
                    .isEqualTo("FACILITE_CAISSE:TRIMESTRIEL:2:2026:74391.7600:71696.4400");
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=67"))
                    .isEqualTo("DROIT_CONSTATE:TRIMESTRIEL:2:2026:202336.5700:193047.0000:202336.5700");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=66")).isEqualTo("-2695.3200");
            assertThat(texte(st, "SELECT montant_facture-montant_calcule FROM agios WHERE id=67")).isEqualTo("9289.5700");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=68")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM transaction WHERE id=3962")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' WHERE a.id IN (66,67) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) || ':' || count(*) FROM transaction WHERE rapprochement_id=51")).isEqualTo("274033.01:0.00:2");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (7,64)")).isEqualTo("0");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=66 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("66:74391.76");
            assertThat(texte(st, "SELECT agios_id || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=67 AND trimestre_id IS NULL GROUP BY agios_id")).isEqualTo("67:193047.00");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=29541.03 WHERE id=3962");
        }
        assertThatThrownBy(() -> migrer(url, "70")).hasStackTraceContaining("V70 : agios 66, 67 et 68");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id IN (7,64)")).isEqualTo("2");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id=68")).isEqualTo("1");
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
        migrer(url, "69");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (51,1,0,'CLOTURE_DEFINITIVE','2026-07-14',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(66,1,71696.44,'PAYE','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01'),"
                    + "(67,1,172795.55,'PAYE','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01'),"
                    + "(68,1,29541.02,'PAYE','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3960,66,1,51,71696.44,0,0,0,'AGIOS','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01'),"
                    + "(3961,67,1,51,172795.55,0,0,0,'AGIOS','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01'),"
                    + "(3962,68,1,51,29541.02,0,0,0,'AGIOS','AGIOS / 2EME TRIMESTRE 2026','AGIOS / 2EME TRIMESTRE 2026','2026-07-01','2026-07-14','2026-07-01')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(7,1,'FACILITE_CAISSE',2026,2,'2026-04-01','2026-06-30',76,91,67628.89,6762.87,74391.76,'CLOTURE'),"
                    + "(64,1,'DROIT_CONSTATE',2026,2,'2026-04-01','2026-06-30',85,91,175497.34,17549.66,193047.00,'OUVERT')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('FACILITE_CAISSE','2026-04-01',1,-1000000,1000000,6.9,100.00,10.00,110.00,7,now(),0),('FACILITE_CAISSE','2026-06-30',1,-2000000,2000000,6.9,200.00,20.00,74281.76,7,now(),0),"
                    + "('DROIT_CONSTATE','2026-04-01',1,1000000,1000000,6.65,100.00,10.00,110.00,64,now(),0),('DROIT_CONSTATE','2026-06-30',1,2000000,2000000,6.65,200.00,20.00,192937.00,64,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
