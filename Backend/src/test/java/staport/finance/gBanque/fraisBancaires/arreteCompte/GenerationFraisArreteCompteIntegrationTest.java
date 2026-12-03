package staport.finance.gBanque.fraisBancaires.arreteCompte;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigRequestDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.service.GenerationFraisArreteCompteService;
import staport.finance.gBanque.fraisBancaires.arreteCompte.service.IFraisArreteCompteConfigService;

import java.math.BigDecimal;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-20 : frais d'arrêté de compte générés à chaque fin de trimestre, par type d'agios trimestriel existant. */
class GenerationFraisArreteCompteIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 900301L;
    private static final long BANQUE_SANS_CONFIG = 900302L;
    private static final int ANNEE = 2026;

    @Autowired private GenerationFraisArreteCompteService generation;
    @Autowired private IFraisArreteCompteConfigService configService;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("Un frais par type d'agios trimestriel non nul ; zéro, absent, factoring et autres banques ignorés ; idempotent")
    void genereUnFraisParTypeExistant() {
        preparerDonnees();

        GenerationFraisArreteCompteService.Resultat premier = generation.generer(ANNEE, 4);

        assertThat(premier.generes()).as("facilité de caisse (facturé 2000 prime sur calculé) et préfinancement").isEqualTo(2);
        assertThat(premier.dejaPresents()).isZero();
        List<String> frais = jdbc.queryForList(
                "SELECT libelle || '|' || montant || '|' || date_emission || '|' || status || '|' || observation FROM frais_bancaire "
                        + "WHERE banque_id=? ORDER BY libelle", String.class, BANQUE);
        assertThat(frais).containsExactly(
                "Frais arrêté de compte BANQUE ARRETE – Facilité de caisse – T4 2026|110.0000|2026-12-31|PREVU|"
                        + "Frais arrêté de compte BANQUE ARRETE – Facilité de caisse – T4 2026",
                "Frais arrêté de compte BANQUE ARRETE – Préfinancement – T4 2026|110.0000|2026-12-31|PREVU|"
                        + "Frais arrêté de compte BANQUE ARRETE – Préfinancement – T4 2026");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM frais_bancaire WHERE banque_id=?", Integer.class, BANQUE_SANS_CONFIG))
                .as("banque sans configuration : aucun frais").isZero();

        GenerationFraisArreteCompteService.Resultat second = generation.generer(ANNEE, 4);
        assertThat(second.generes()).as("anti-doublon sur le libellé").isZero();
        assertThat(second.dejaPresents()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM frais_bancaire WHERE banque_id=?", Integer.class, BANQUE)).isEqualTo(2);

        assertThat(generation.generer(ANNEE, 3).generes()).as("aucun agios au trimestre 3").isZero();
    }

    @Test
    @DisplayName("Générations simultanées (planificateur + rattrapage) : aucun doublon")
    void generationsSimultanees() throws Exception {
        preparerDonnees();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            List<java.util.concurrent.Future<GenerationFraisArreteCompteService.Resultat>> futurs = new java.util.ArrayList<>();
            for (int i = 0; i < 4; i++) futurs.add(pool.submit(() -> generation.generer(ANNEE, 4)));
            int generes = 0;
            for (var f : futurs) generes += f.get().generes();
            assertThat(generes).as("une seule exécution crée les frais").isEqualTo(2);
        } finally {
            pool.shutdown();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM frais_bancaire WHERE banque_id=?", Integer.class, BANQUE)).isEqualTo(2);
    }

    @Test
    @DisplayName("Rattrapage : refusé tant que le trimestre n'est pas terminé ; ignore un trimestre déjà saisi à la main sans type")
    void rattrapageManuel() {
        preparerDonnees();

        assertThatThrownBy(() -> generation.rattraper(java.time.LocalDate.now().getYear() + 1, 1))
                .isInstanceOf(staport.finance.gBanque.exception.customExceptions.ValidationException.class)
                .hasMessageContaining("n'est pas terminé");

        // Frais historique saisi à la main (un libellé, sans type, daté du début du trimestre suivant) pour T4 2026 : plus rien n'est généré pour la banque.
        jdbc.update("INSERT INTO frais_bancaire (montant, banque_id, date_emission, libelle, observation, status) "
                + "VALUES (110, ?, '2027-01-01', 'Frais arrêté de compte BANQUE ARRETE – T4 2026', 'saisie manuelle', 'PAYE')", BANQUE);
        GenerationFraisArreteCompteService.Resultat r = generation.generer(ANNEE, 4);
        assertThat(r.generes()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM frais_bancaire WHERE banque_id=?", Integer.class, BANQUE)).isEqualTo(1);
    }

    @Test
    @DisplayName("Une seule configuration par banque ; montant strictement positif")
    void uneConfigurationParBanque() {
        preparerDonnees();
        jdbc.update("DELETE FROM frais_arrete_compte_config WHERE banque_id=?", BANQUE_SANS_CONFIG);

        configService.create(new FraisArreteCompteConfigRequestDto(BANQUE_SANS_CONFIG, new BigDecimal("75.00")));

        assertThat(jdbc.queryForObject("SELECT montant FROM frais_arrete_compte_config WHERE banque_id=?", BigDecimal.class, BANQUE_SANS_CONFIG))
                .isEqualByComparingTo("75.00");
        assertThatThrownBy(() -> configService.create(new FraisArreteCompteConfigRequestDto(BANQUE_SANS_CONFIG, new BigDecimal("80.00"))))
                .isInstanceOf(DuplicateEntryException.class);
        jdbc.update("DELETE FROM frais_arrete_compte_config WHERE banque_id=?", BANQUE_SANS_CONFIG);
    }

    @Test
    @DisplayName("GBAN-94 : plusieurs agios de marché d'un même type (et leur fusion) ne donnent qu'un frais pour ce type")
    void unFraisParTypeQuelQueSoitLeNombreDeMarches() {
        long banque = 974301L;
        nettoyerBanqueMarches(banque);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                insererBanque(st, banque, "BANQUE MARCHES");
                for (int i = 1; i <= 3; i++) {
                    st.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                            + "VALUES (" + (974300 + i) + ", " + banque + ", true, now(), now(), 1000, 'M-" + i + "', 'MO', 'MARCHE " + i + "')");
                }
                st.execute("INSERT INTO frais_arrete_compte_config (banque_id, montant) VALUES (" + banque + ", 110.00)");
                // Trois agios de droits constatés T4 2026, un par marché, dont deux fusionnés dans l'agios 974304.
                st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, "
                        + "periode_numero, annee, montant_calcule, groupe) VALUES (974304, " + banque + ", 'PREVU', 'Fusion', 'Fusion', "
                        + "'2026-12-31', 'DROIT_CONSTATE', 'TRIMESTRIEL', 4, " + ANNEE + ", 150, true)");
                for (int i = 1; i <= 3; i++) {
                    st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, "
                            + "periode_numero, annee, montant_calcule, marche_id, agios_groupe_id) VALUES (" + (974300 + i) + ", " + banque
                            + ", 'PREVU', 'DC M" + i + "', 'DC M" + i + "', '2026-12-31', 'DROIT_CONSTATE', 'TRIMESTRIEL', 4, " + ANNEE
                            + ", " + (i * 50) + ", " + (974300 + i) + ", " + (i < 3 ? "974304" : "NULL") + ")");
                }
                st.execute("SET session_replication_role = origin");
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });

        generation.generer(ANNEE, 4);

        try {
            assertThat(jdbc.queryForList("SELECT libelle FROM frais_bancaire WHERE banque_id = ?", String.class, banque))
                    .containsExactly("Frais arrêté de compte BANQUE MARCHES – Droit constaté – T4 2026");
        } finally {
            // Base partagée par toute la suite : rien ne doit rester (les exports lisent tous les agios et leurs marchés).
            nettoyerBanqueMarches(banque);
        }
    }

    private void nettoyerBanqueMarches(long banque) {
        jdbc.update("DELETE FROM frais_bancaire WHERE banque_id = ?", banque);
        jdbc.update("UPDATE agios SET agios_groupe_id = NULL WHERE banque_id = ?", banque);
        jdbc.update("DELETE FROM agios WHERE banque_id = ?", banque);
        jdbc.update("DELETE FROM marches WHERE banque_id = ?", banque);
        jdbc.update("DELETE FROM frais_arrete_compte_config WHERE banque_id = ?", banque);
        jdbc.update("DELETE FROM banque WHERE id = ?", banque);
    }

    private void preparerDonnees() {
        jdbc.update("DELETE FROM frais_bancaire WHERE banque_id IN (?, ?)", BANQUE, BANQUE_SANS_CONFIG);
        jdbc.update("DELETE FROM agios WHERE banque_id IN (?, ?)", BANQUE, BANQUE_SANS_CONFIG);
        jdbc.update("DELETE FROM frais_arrete_compte_config WHERE banque_id IN (?, ?)", BANQUE, BANQUE_SANS_CONFIG);
        jdbc.update("DELETE FROM banque WHERE id IN (?, ?)", BANQUE, BANQUE_SANS_CONFIG);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                insererBanque(st, BANQUE, "BANQUE ARRETE");
                insererBanque(st, BANQUE_SANS_CONFIG, "BANQUE SANS CONFIG");
                st.execute("INSERT INTO frais_arrete_compte_config (banque_id, montant) VALUES (" + BANQUE + ", 110.00)");
                // Facilité de caisse : calculé 5000, facturé 2000 -> compte pour 2000 ; droit constaté à zéro ; préfinancement 1200.
                agios(st, 900301, BANQUE, "FACILITE_CAISSE", "TRIMESTRIEL", 4, "montant_calcule, montant_facture", "5000, 2000");
                agios(st, 900302, BANQUE, "DROIT_CONSTATE", "TRIMESTRIEL", 4, "montant_calcule", "0");
                agios(st, 900303, BANQUE, "PREFINANCEMENT", "TRIMESTRIEL", 4, "montant_calcule", "1200");
                // Factoring mensuel de décembre : jamais concerné.
                agios(st, 900304, BANQUE, "FACTORING", "MENSUEL", 12, "montant_calcule", "900");
                // Banque sans configuration : ses agios ne génèrent rien.
                agios(st, 900305, BANQUE_SANS_CONFIG, "FACILITE_CAISSE", "TRIMESTRIEL", 4, "montant_calcule", "3000");
                st.execute("SET session_replication_role = origin");
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
    }

    private static void insererBanque(Statement st, long id, String nom) throws java.sql.SQLException {
        st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                + "VALUES (" + id + ", now(), now(), 'IT-ARRETE-" + id + "', 'AGENCE', '" + nom + "', 'ADRESSE', 'MAD', decode('00', 'hex'))");
    }

    private static void agios(Statement st, long id, long banque, String type, String periodicite, int periode,
                              String colonnesMontant, String valeursMontant) throws java.sql.SQLException {
        st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, "
                + "periode_numero, annee, " + colonnesMontant + ") VALUES (" + id + ", " + banque + ", 'PREVU', 'Agios " + id
                + "', 'Agios " + id + "', '2026-12-31', '" + type + "', '" + periodicite + "', " + periode + ", " + ANNEE + ", "
                + valeursMontant + ")");
    }
}
