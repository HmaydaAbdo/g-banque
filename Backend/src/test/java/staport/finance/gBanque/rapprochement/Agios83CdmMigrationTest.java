package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios83CdmMigrationTest extends AbstractMigrationTest {

    @Test
    void ventileLeDebitEnUnAgiosParLcnSansChangerLeTotal() throws Exception {
        String url = preparerSource();
        migrer(url, "73");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_annuel FROM agios WHERE id=83"))
                    .isEqualTo("ESCOMPTE_LCN:487:4167.2400:4583.9600:4647.0200:5.5000");
            assertThat(texte(st, "SELECT type_agios || ':' || lcn_id || ':' || montant_calcule_ht || ':' || montant_calcule || ':' || montant_facture || ':' || taux_annuel FROM agios WHERE id<>83"))
                    .isEqualTo("ESCOMPTE_LCN:488:3955.2400:4350.7600:4413.8100:5.5000");
            assertThat(texte(st, "SELECT sum(montant_facture-montant_calcule) FROM agios")).isEqualTo("126.1100");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE transaction_source='AGIOS' AND rapprochement_id=63"))
                    .isEqualTo("9060.83:0.00");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent AND t.transaction_source='AGIOS' "
                    + "WHERE t.debit=a.montant AND t.libelle=a.libelle AND t.observation=a.observation AND t.rapprochement_id=63 AND t.date_valeur='2026-09-25'"))
                    .isEqualTo("2");
            assertThat(texte(st, "SELECT id FROM transaction WHERE referent=83 AND transaction_source='AGIOS'")).isEqualTo("5674");
            assertThat(texte(st, "SELECT count(*) FROM rapprochement WHERE id=63 AND statut='CLOTURE_DEFINITIVE'")).isEqualTo("1");
        }
    }

    @Test
    void refuseUneLcnDifferenteSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE lcns SET date_echeance='2026-12-11' WHERE id=487");
        }
        assertThatThrownBy(() -> migrer(url, "73")).hasStackTraceContaining("V73 : agios 83");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("1");
            assertThat(texte(st, "SELECT debit FROM transaction WHERE id=5674")).isEqualTo("9060.83");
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
        migrer(url, "72");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (4,now(),now(),'TEST','AGENCE','CDM','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (13,4,2,true,'2025-10-31','2026-10-31',5.5,now(),now())");
            st.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_valeur,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES "
                    + "(487,4,'1222397',368600.80,'2026-09-28','2026-09-28','2026-12-10','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',13),"
                    + "(488,4,'1222396',375200.40,'2026-09-28','2026-09-28','2026-12-05','B','L','O','REGLE','ENCAISSEMENT','ESCOMPTE',13)");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (63,4,0,'CLOTURE_DEFINITIVE','2026-09-28',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES (83,4,9060.83,'PAYE','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-09-28','2026-09-28','2026-09-25')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(5664,487,4,63,0,368600.80,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-09-28','2026-09-28','2026-09-28'),"
                    + "(5665,488,4,63,0,375200.40,0,0,'LCN_ESCOMPTE','LCN','LCN','2026-09-28','2026-09-28','2026-09-28'),"
                    + "(5674,83,4,63,9060.83,0,0,0,'AGIOS','Agios / Escompte LCN ','Agios / Escompte LCN ','2026-09-28','2026-09-28','2026-09-25')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
