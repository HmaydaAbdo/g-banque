package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Agios5556CihMigrationTest extends AbstractMigrationTest {

    @Test
    void reprendLePrincipalEtRattacheLeComplement() throws Exception {
        String url = preparerSource();
        migrer(url, "62");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT type_agios || ':' || periodicite || ':' || periode_numero || ':' || annee || ':' || montant_calcule || ':' || montant_facture FROM agios WHERE id=56"))
                    .isEqualTo("PREFINANCEMENT:TRIMESTRIEL:2:2026:100918.0900:100524.4800");
            assertThat(texte(st, "SELECT type_agios || ':' || periode_numero || ':' || annee || ':' || coalesce(montant_calcule::text,'null') || ':' || montant_facture || ':' || agios_principal_id FROM agios WHERE id=55"))
                    .isEqualTo("PREFINANCEMENT:2:2026:null:1502.8100:56");
            assertThat(texte(st, "SELECT count(*) FROM transaction t JOIN agios a ON a.id=t.referent WHERE t.id IN (3664,3665) AND t.libelle=a.libelle AND t.observation=a.observation AND t.debit=a.montant")).isEqualTo("2");
            assertThat(texte(st, "SELECT sum(debit) || ':' || sum(tva_deductible) FROM transaction WHERE id IN (3664,3665)")).isEqualTo("102027.29:0.00");
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=16")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) || ':' || sum(agios_ttc) FROM agios_journalier WHERE agios_id=56 AND trimestre_id IS NULL")).isEqualTo("2:100918.09");
        }
    }

    @Test
    void refuseUnDebitDifferentSansRienModifier() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE transaction SET debit=1502.82 WHERE id=3664");
        }
        assertThatThrownBy(() -> migrer(url, "62")).hasStackTraceContaining("V62 : agios 55 et 56");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios_trimestriel WHERE id=16")).isEqualTo("1");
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
        migrer(url, "61");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (8,now(),now(),'TEST','AGENCE','CIH','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (43,8,0,'CLOTURE_DEFINITIVE','2026-06-30',now(),now())");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission,date_operation,date_valeur) VALUES "
                    + "(55,8,1502.81,'PAYE','AGIOS 2EME TRIMETSRE 2026','AGIOS 2EME TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30'),"
                    + "(56,8,100524.48,'PAYE','AGIOS 2EME TRIMETSRE 2026','AGIOS 2EME TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30')");
            st.execute("INSERT INTO transaction(id,referent,banque_id,rapprochement_id,debit,credit,tva_deductible,tva_collectee,transaction_source,libelle,observation,date_emission,date_operations,date_valeur) VALUES "
                    + "(3664,55,8,43,1502.81,0,0,0,'AGIOS','AGIOS 2EME TRIMETSRE 2026','AGIOS 2EME TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30'),"
                    + "(3665,56,8,43,100524.48,0,0,0,'AGIOS','AGIOS 2EME TRIMETSRE 2026','AGIOS 2EME TRIMETSRE 2026','2026-06-30','2026-06-30','2026-06-30')");
            st.execute("INSERT INTO agios_trimestriel(id,banque_id,type_agios,annee,trimestre,date_debut,date_fin,nb_jours_calcules,nb_jours_total,total_agios_ht,total_tva,total_agios_ttc,statut) VALUES "
                    + "(16,8,'PREFINANCEMENT',2026,2,'2026-04-01','2026-06-30',91,91,91743.47,9174.62,100918.09,'CLOTURE')");
            st.execute("INSERT INTO agios_journalier(type_agios,date_valeur,banque_id,solde_journalier,base_calcul,taux_applique,agios_ht,tva,agios_ttc,trimestre_id,date_calcul,nb_recalculs) VALUES "
                    + "('PREFINANCEMENT','2026-04-01',8,1000000,1000000,4.85,100.00,10.00,110.00,16,now(),0),('PREFINANCEMENT','2026-06-30',8,2000000,2000000,4.85,200.00,20.00,100808.09,16,now(),0)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
