package staport.finance.gBanque.cautions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V112 — circuit des demandes de caution sans scan : états renommés, dépôt électronique après la DAF, validations reprises
 * des scans, dossier de signature supprimé, comptes du circuit créés (GBAN-75, GBAN-76, GBAN-77).
 */
class CircuitSansScanMigrationTest extends AbstractMigrationTest {

    private static final String DEMANDE = "INSERT INTO demande_caution (id, contexte, reference_contexte, nom_marche, montant_marche, "
            + "type_caution, modele_caution, montant_caution, maitre_ouvrage, date_souhaitee, statut, cree_par, created_at, "
            + "ville_execution, mode_depot, dossier_id, banque_id) VALUES ";

    @Test
    @DisplayName("V112 : états, validations reprises des scans, dossiers supprimés, courriers conservés, comptes avec leur rôle")
    void convertitLeCircuit() throws Exception {
        String url = baseJetable();
        migrer(url, "111");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("INSERT INTO department (id, created_at, name) VALUES (1, now(), 'Finance'), (2, now(), 'MARCHES')");
            st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                    + "VALUES (1, now(), now(), 'V112', 'AGENCE', 'BANQUE V112', 'ADRESSE', 'MAD', decode('00', 'hex'))");
            st.execute("INSERT INTO dossier_signature (id, statut, cree_par, created_at, scan_dt_nom, scan_dt_contenu, scan_dt_depose_par, "
                    + "scan_dt_depose_le) VALUES (10, 'A_SIGNER_DAF', 'agent', now(), 'dt.pdf', decode('01', 'hex'), 'marches.dt', "
                    + "TIMESTAMPTZ '2026-11-20 10:00:00+01')");
            st.execute("INSERT INTO dossier_signature (id, statut, cree_par, created_at, scan_dt_nom, scan_dt_contenu, scan_dt_depose_par, "
                    + "scan_dt_depose_le, scan_signe_nom, scan_signe_contenu, scan_signe_depose_par, scan_signe_depose_le) VALUES (11, "
                    + "'A_RECUPERER_SECRETARIAT', 'agent', now(), 'dt.pdf', decode('01', 'hex'), 'marches.dt', TIMESTAMPTZ '2026-11-20 10:00:00+01', "
                    + "'signe.pdf', decode('01', 'hex'), 'finance.daf', TIMESTAMPTZ '2026-11-21 11:00:00+01')");
            st.execute(DEMANDE
                    + "(1, 'APPEL_OFFRES', 'AO-1', 'Objet', 1000, 'PROVISOIRE', 'STANDARD', 100, 'MO', DATE '2026-12-20', 'A_SIGNER_DT', 'agent', now(), 'Rabat', 'PHYSIQUE', NULL, NULL), "
                    + "(2, 'APPEL_OFFRES', 'AO-2', 'Objet', 1000, 'PROVISOIRE', 'STANDARD', 100, 'MO', DATE '2026-12-20', 'A_SIGNER_DAF', 'agent', now(), 'Rabat', 'PHYSIQUE', 10, NULL), "
                    + "(3, 'APPEL_OFFRES', 'AO-3', 'Objet', 1000, 'PROVISOIRE', 'STANDARD', 100, 'MO', DATE '2026-12-20', 'A_RECUPERER_SECRETARIAT', 'agent', now(), 'Rabat', 'PHYSIQUE', 11, 1), "
                    + "(4, 'APPEL_OFFRES', 'AO-4', 'Objet', 1000, 'PROVISOIRE', 'STANDARD', 100, 'MO', DATE '2026-12-20', 'A_RECUPERER_SECRETARIAT', 'agent', now(), 'Rabat', 'ELECTRONIQUE', 11, 1)");
            st.execute("INSERT INTO envoi_email_banque (dossier_id, demande_id, banque_id, destinataires, objet, envoye_par, envoye_le) "
                    + "VALUES (11, 3, 1, 'banque@exemple.ma', 'Objet', 'finance', now())");
        }

        migrer(url, null);

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(id || ':' || statut, ',' ORDER BY id) FROM demande_caution"))
                    .isEqualTo("1:A_VALIDER_DT,2:A_VALIDER_DAF,3:A_RECUPERER_SECRETARIAT,4:A_DEPOSER_PORTAIL");
            assertThat(texte(st, "SELECT string_agg(id || ':' || coalesce(validation_dt_par, '-') || ':' || coalesce(validation_daf_par, '-'), ',' "
                    + "ORDER BY id) FROM demande_caution"))
                    .isEqualTo("1:-:-,2:marches.dt:-,3:marches.dt:finance.daf,4:marches.dt:finance.daf");
            assertThat(texte(st, "SELECT count(*) FROM information_schema.tables WHERE table_name LIKE 'dossier_signature%'")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM envoi_email_banque WHERE demande_id = 3")).isEqualTo("1");
            assertThat(texte(st, "SELECT string_agg(u.username || ':' || d.name || ':' || r.role_in_dept, ',' ORDER BY u.username) FROM users u "
                    + "JOIN user_department_role r ON r.user_id = u.id JOIN department d ON d.id = r.department_id"))
                    .isEqualTo("agent.marches:MARCHES:MEMBER,daf.finance:Finance:DIRECTOR,dt.marches:MARCHES:DIRECTOR");

            // Les contraintes protègent les nouvelles règles : un refus a son motif, une caution diverse son fournisseur
            assertThatThrownBy(() -> st.execute("UPDATE demande_caution SET statut = 'REFUSEE' WHERE id = 1")).hasMessageContaining("ck_demande_caution_refus");
            assertThatThrownBy(() -> st.execute("UPDATE demande_caution SET contexte = 'FOURNISSEUR', type_caution = 'DIVERSE' WHERE id = 1"))
                    .hasMessageContaining("ck_demande_caution_fournisseur");
        }
    }

    @Test
    @DisplayName("V112 : sur une base sans département, les comptes sont créés sans rôle ; un compte existant n'est pas touché")
    void comptesSansDepartement() throws Exception {
        String vierge = baseJetable();
        migrer(vierge, "111");
        try (var c = connexion(vierge); Statement st = c.createStatement()) {
            st.execute("INSERT INTO users (username, password, enabled, is_system_admin) VALUES ('dt.marches', 'inchange', false, false)");
        }
        migrer(vierge, null);
        try (var c = connexion(vierge); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM users WHERE username IN ('agent.marches', 'dt.marches', 'daf.finance')")).isEqualTo("3");
            assertThat(texte(st, "SELECT password || ':' || enabled FROM users WHERE username = 'dt.marches'")).isEqualTo("inchange:false");
            assertThat(texte(st, "SELECT count(*) FROM user_department_role")).isEqualTo("0");
        }
    }
}
