package staport.finance.gBanque.rapprochement;

import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-46 : la colonne agios.montant disparaît ; ne restent que le calculé (TTC) et le facturé. */
class Agios90SuppressionMontantMigrationTest extends AbstractMigrationTest {

    @Test
    void supprimeLaColonneMontantEtLaChargeFixeAgios() throws Exception {
        String url = preparerSource();
        migrer(url, "90");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM information_schema.columns WHERE table_name='agios' AND column_name='montant'"))
                    .as("colonne montant supprimée").isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM information_schema.columns WHERE table_name='agios_aud' AND column_name='montant'"))
                    .as("l'historique Envers conserve sa colonne").isEqualTo("1");
            assertThat(texte(st, "SELECT montant_facture FROM agios WHERE id=1")).as("saisie manuelle payée : son montant devient son facturé").isEqualTo("1500.0000");
            assertThat(texte(st, "SELECT montant_calcule FROM agios WHERE id=2")).as("agios prévu : calculé conservé").isEqualTo("290768.7400");
            assertThat(texte(st, "SELECT count(*) FROM charge_fixe_config WHERE type='AGIOS'")).as("plus de charge fixe AGIOS").isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM charge_fixe_config WHERE id=16")).as("les autres charges fixes restent").isEqualTo("1");
        }
    }

    @Test
    void lesContraintesAcceptentLaSaisieManuelleSurLeFactureEtRefusentUnAgiosSansMontant() throws Exception {
        String url = preparerSource();
        migrer(url, "90");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("INSERT INTO agios(id,banque_id,status,libelle,observation,date_emission,montant_facture) "
                    + "VALUES (10,1,'PREVU','Saisie manuelle','Saisie manuelle','2026-11-21',250.00)");
            assertThatThrownBy(() -> st.execute("INSERT INTO agios(id,banque_id,status,libelle,observation,date_emission) "
                    + "VALUES (11,1,'PREVU','Sans montant','Sans montant','2026-11-21')"))
                    .as("une saisie manuelle sans facturé").isInstanceOf(SQLException.class)
                    .hasMessageContaining("ck_agios_reprise_complete");
            assertThatThrownBy(() -> st.execute("INSERT INTO charge_fixe_config(id,append_periode,jour_emission,mois_precedent,montant,banque_id,type,libelle) "
                    + "VALUES (99,false,1,false,10,1,'AGIOS','X')"))
                    .as("le type AGIOS n'existe plus pour les charges fixes").isInstanceOf(SQLException.class);
        }
    }

    @Test
    void laVueDesEncoursPorteLeFactureSinonLeCalcule() throws Exception {
        String url = preparerSource();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT montant FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=3"))
                    .as("agios prévu avec facturé (saisie manuelle) : facturé").isEqualTo("777.00");
            assertThat(texte(st, "SELECT montant FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=2"))
                    .as("agios prévu sans facturé : calculé").isEqualTo("290768.74");
            assertThat(texte(st, "SELECT count(*) FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=1"))
                    .as("agios payé : hors encours").isEqualTo("0");
        }
    }

    @Test
    void refuseUnAgiosPayeDontLeMontantDiffereDuFacture() throws Exception {
        String url = preparerSource();
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("UPDATE agios SET status='PAYE', montant_facture=95.00 WHERE id=2");
        }
        assertThatThrownBy(() -> migrer(url, "90")).hasStackTraceContaining("V90 : le montant d'un agios payé diffère de son facturé");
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
        migrer(url, "89");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (1,now(),now(),'TEST','AGENCE','BMCI','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(1,1,1500.00,'PAYE','Agios payé','Agios payé','2026-10-01')");
            st.execute("INSERT INTO agios(id,banque_id,montant,montant_calcule,status,libelle,observation,date_emission,type_agios,periodicite,periode_numero,annee) VALUES "
                    + "(2,1,291790.35,290768.74,'PREVU','Agios prévu','Agios prévu','2026-11-01','FACILITE_CAISSE','TRIMESTRIEL',4,2026)");
            st.execute("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,date_emission) VALUES "
                    + "(3,1,777.00,'PREVU','Saisie manuelle','Saisie manuelle','2026-11-05')");
            st.execute("INSERT INTO charge_fixe_config(id,append_periode,jour_emission,mois_precedent,montant,banque_id,type,libelle) VALUES "
                    + "(15,false,1,false,110.00,1,'AGIOS','AGIOS UTILISATION LIGNE ASMN FACTORING'),"
                    + "(16,false,1,false,50.00,1,'FRAIS_BANCAIRE','FRAIS TEST')");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
