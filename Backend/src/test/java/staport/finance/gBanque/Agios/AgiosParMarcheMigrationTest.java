package staport.finance.gBanque.Agios;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.AbstractMigrationTest;

import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V110 (GBAN-92) : les agios à payer « propres » du préfinancement trimestriel, des droits constatés et du factoring sont
 * divisés en un agios par marché ; les agios payés et les agios à payer déjà engagés (facturé, complément, transaction)
 * ne sont pas touchés.
 */
class AgiosParMarcheMigrationTest extends AbstractMigrationTest {

    @Test
    @DisplayName("Un agios à payer est divisé par marché ; détail rattaché, marché sans encours écarté, payé intact")
    void diviseLesAgiosAPayerParMarche() throws Exception {
        String url = preparerSource();
        migrer(url, "110");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE id = 500")).as("agios d'origine remplacé").isEqualTo("0");
            assertThat(texte(st, "SELECT string_agg(libelle || '|' || montant_calcule || '|' || status || '|' || periodicite || '|' "
                    + "|| periode_numero || '|' || annee || '|' || date_emission, ';' ORDER BY libelle) FROM agios WHERE marche_id IS NOT NULL"))
                    .isEqualTo("AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025|30.0000|PREVU|TRIMESTRIEL|4|2026|2026-10-01;"
                            + "AGIOS / DROITS CONSTATÉS T4 2026 – M-B|5.0000|PREVU|TRIMESTRIEL|4|2026|2026-10-01");
            assertThat(texte(st, "SELECT observation FROM agios WHERE marche_id = 1"))
                    .isEqualTo("Division par marché de l'agios n° 500 « AGIOS / DROITS CONSTATÉS T4 2026 »");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier j JOIN agios a ON a.id = j.agios_id "
                    + "WHERE a.marche_id IS NOT NULL AND a.marche_id = j.marche_id")).as("détail rattaché à l'agios de son marché").isEqualTo("3");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE marche_id = 3")).as("marché sans encours ni montant écarté").isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id = 501")).as("détail de l'agios payé intact").isEqualTo("1");
            assertThat(texte(st, "SELECT status || '|' || coalesce(marche_id::text, 'sans') || '|' || montant_facture FROM agios WHERE id = 501"))
                    .isEqualTo("PAYE|sans|99.0000");
            assertThat(texte(st, "SELECT status || '|' || coalesce(marche_id::text, 'sans') FROM agios WHERE id = 502"))
                    .as("agios à payer avec facturé non divisé").isEqualTo("PREVU|sans");
            assertThat(texte(st, "SELECT count(*) FROM agios_journalier WHERE agios_id = 502")).isEqualTo("1");
        }
    }

    @Test
    @DisplayName("Un deuxième agios principal du même marché et de la même période est refusé")
    void unSeulAgiosParMarcheEtPeriode() throws Exception {
        String url = preparerSource();
        migrer(url, "110");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> st.execute(
                    "INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, libelle, observation, status, marche_id) "
                            + "VALUES ('DROIT_CONSTATE', 'TRIMESTRIEL', 4, 2026, 0, 1, 'L', 'O', 'PREVU', 1)"))
                    .hasMessageContaining("uk_agios_periode_marche");
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> st.execute(
                    "INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, libelle, observation, status, marche_id) "
                            + "VALUES ('FACILITE_CAISSE', 'TRIMESTRIEL', 4, 2026, 0, 1, 'L', 'O', 'PREVU', 2)"))
                    .as("la facilité de caisse ne porte pas de marché").hasMessageContaining("ck_agios_marche");
        }
    }

    @Test
    @DisplayName("V111 : une fusion est sans marché et un membre porte un marché")
    void reglesDeLaFusion() throws Exception {
        String url = preparerSource();
        migrer(url, "111");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            String fusion = "INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, libelle, observation, status, groupe, marche_id) "
                    + "VALUES ('DROIT_CONSTATE', 'TRIMESTRIEL', 4, 2026, 0, 1, 'L', 'O', 'PREVU', true, ";
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> st.execute(fusion + "2)")).hasMessageContaining("ck_agios_groupe");
            st.execute(fusion + "NULL)");
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> st.execute("UPDATE agios SET agios_groupe_id = 501 WHERE id = 502"))
                    .as("un agios sans marché n'est jamais membre").hasMessageContaining("ck_agios_groupe");
            assertThat(texte(st, "SELECT count(*) FROM agios WHERE groupe")).isEqualTo("1");
        }
    }

    @Test
    @DisplayName("V113 : observation « type – marché(s) – période » pour les agios de marché et les fusions à payer ; payé et saisie manuelle intacts")
    void observationParMarche() throws Exception {
        String url = preparerSource();
        migrer(url, "112");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            String ids = texte(st, "SELECT string_agg(id::text, ',' ORDER BY marche_id) FROM agios WHERE marche_id IS NOT NULL");
            st.execute("INSERT INTO agios (id, type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, libelle, observation, status, groupe) "
                    + "VALUES (900, 'DROIT_CONSTATE', 'TRIMESTRIEL', 4, 2026, 35, 1, 'AGIOS / DROITS CONSTATÉS T4 2026 – FUSION HZ/18/2025, M-B', "
                    + "'Fusion des agios n° " + ids.replace(",", ", ") + "', 'PREVU', true)");
            st.execute("UPDATE agios SET agios_groupe_id = 900 WHERE marche_id IS NOT NULL");
            st.execute("INSERT INTO agios (id, type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, libelle, observation, status, marche_id) "
                    + "VALUES (901, 'FACTORING', 'MENSUEL', 11, 2026, 4, 1, 'AGIOS / FACTORING 11/2026 – M-C', 'AGIOS / FACTORING 11/2026 – M-C', 'PREVU', 3),"
                    + "(902, 'FACTORING', 'MENSUEL', 10, 2026, 4, 1, 'AGIOS / FACTORING 10/2026 – M-C', 'Saisie à la main', 'PREVU', 3)");
        }
        migrer(url, "113");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT string_agg(observation, ';' ORDER BY marche_id) FROM agios WHERE agios_groupe_id = 900"))
                    .isEqualTo("Droits Constatés – Marché HZ/18/2025 – T4 2026;Droits Constatés – Marché M-B – T4 2026");
            assertThat(texte(st, "SELECT observation FROM agios WHERE id = 900")).isEqualTo("Droits Constatés – Marchés HZ/18/2025, M-B – T4 2026");
            assertThat(texte(st, "SELECT observation FROM agios WHERE id = 901")).as("observation recopiée du libellé").isEqualTo("Factoring – Marché M-C – 11/2026");
            assertThat(texte(st, "SELECT observation FROM agios WHERE id = 902")).as("saisie à la main conservée").isEqualTo("Saisie à la main");
            assertThat(texte(st, "SELECT observation FROM agios WHERE id = 501")).as("agios payé intact").isEqualTo("AGIOS DC T3");
        }
    }

    @Test
    @DisplayName("Une base vierge migre jusqu'au bout")
    void accepteUneBaseVierge() throws Exception {
        String url = baseJetable();
        migrer(url, null);
        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM agios")).isEqualTo("0");
        }
    }

    private static String preparerSource() throws Exception {
        String url = baseJetable();
        migrer(url, "109");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            st.execute("SET session_replication_role=replica");
            st.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) "
                    + "VALUES (1,now(),now(),'TEST','AGENCE','AWB','ADRESSE','MAD',decode('00','hex'))");
            st.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) VALUES "
                    + "(1, 1, true, now(), now(), 1000, 'HZ/18/2025', 'MO', 'A'),"
                    + "(2, 1, true, now(), now(), 1000, 'M-B', 'MO', 'B'),"
                    + "(3, 1, true, now(), now(), 1000, 'M-C', 'MO', 'C')");
            st.execute("INSERT INTO agios (id, type_agios, periodicite, periode_numero, annee, montant_calcule, montant_facture, banque_id, "
                    + "date_emission, libelle, observation, status) VALUES "
                    + "(500, 'DROIT_CONSTATE', 'TRIMESTRIEL', 4, 2026, 35, NULL, 1, '2026-10-01', 'AGIOS / DROITS CONSTATÉS T4 2026', 'AGIOS / DROITS CONSTATÉS T4 2026', 'PREVU'),"
                    + "(501, 'DROIT_CONSTATE', 'TRIMESTRIEL', 3, 2026, 98, 99, 1, '2026-07-01', 'AGIOS DC T3', 'AGIOS DC T3', 'PAYE'),"
                    + "(502, 'PREFINANCEMENT', 'TRIMESTRIEL', 4, 2026, 7, 8, 1, '2026-10-01', 'AGIOS PREFI T4', 'AGIOS PREFI T4', 'PREVU')");
            String colonnes = "INSERT INTO agios_journalier (agios_ht, agios_ttc, base_calcul, date_valeur, nb_recalculs, solde_journalier, "
                    + "taux_applique, tva, banque_id, date_calcul, marche_id, type_agios, agios_id) VALUES ";
            st.execute(colonnes
                    + "(9.09, 10, 1000, '2026-10-01', 1, 1000, 5, 0.91, 1, now(), 1, 'DROIT_CONSTATE', 500),"
                    + "(18.18, 20, 1000, '2026-10-02', 1, 1000, 5, 1.82, 1, now(), 1, 'DROIT_CONSTATE', 500),"
                    + "(4.55, 5, 500, '2026-10-01', 1, 500, 5, 0.45, 1, now(), 2, 'DROIT_CONSTATE', 500),"
                    + "(0, 0, 0, '2026-10-01', 1, 0, 5, 0, 1, now(), 3, 'DROIT_CONSTATE', 500),"
                    + "(0, 0, 0, '2026-10-02', 1, 0, 5, 0, 1, now(), 3, 'DROIT_CONSTATE', 500),"
                    + "(89.09, 98, 1000, '2026-07-01', 1, 1000, 5, 8.91, 1, now(), 1, 'DROIT_CONSTATE', 501),"
                    + "(6.36, 7, 1000, '2026-10-01', 1, 1000, 5, 0.64, 1, now(), 1, 'PREFINANCEMENT', 502)");
            st.execute("SET session_replication_role=origin");
        }
        return url;
    }
}
