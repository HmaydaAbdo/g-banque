package staport.finance.gBanque.decomptes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import staport.finance.gBanque.AbstractMigrationTest;
import staport.finance.gBanque.demandesCaution.config.services.CalendrierJoursFeries;
import staport.finance.gBanque.demandesCaution.config.services.JoursNonOuvresService;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Migration V118 (GBAN-98) : les 20 encaissements 2024 et 2025 du marché GUERCIF-NADOR (avance et DP 2 à 20) deviennent
 * des décomptes payés à la BMCI, sans toucher aux décomptes existants ni créer deux fois la même ligne.
 */
class DecomptesGuercifNadorMigrationTest extends AbstractMigrationTest {

    private static final String NOUVEAUX = " FROM decompte WHERE marche_id = 2 AND date_operation < '2026-01-01'";

    @Autowired
    private JoursNonOuvresService joursNonOuvres;

    @Test
    @DisplayName("V118 : 20 décomptes payés créés, total du fichier, décompte existant inchangé")
    void decomptesCrees() throws Exception {
        String url = baseJetable();
        migrer(url, "117");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererMarche(st, "04/2023/DRETLO");
            insererDecompte(st, "2026-01-05", "21458455.94", "ENCAISSEMENT DIRECT", "04/2023/DRETLO");
        }

        migrer(url, null);

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*)" + NOUVEAUX)).isEqualTo("20");
            assertThat(texte(st, "SELECT sum(montant)" + NOUVEAUX)).isEqualTo("248813842.24");
            assertThat(texte(st, "SELECT count(*)" + NOUVEAUX + " AND status = 'PAYE' AND banque_encaissement_id = 3"
                    + " AND date_emission = date_operation AND observation = 'Marche: 04/2023/DRETLO'")).isEqualTo("20");
            assertThat(texte(st, "SELECT libelle" + NOUVEAUX + " AND montant = 6163975.96")).isEqualTo("DP N°  5 GUERCIF-NADOR");
            assertThat(texte(st, "SELECT count(*) FROM transaction")).isEqualTo("0");
            assertThat(texte(st, "SELECT count(*) FROM decompte WHERE montant = 21458455.94 AND libelle = 'ENCAISSEMENT DIRECT'"
                    + " AND observation = '04/2023/DRETLO'")).isEqualTo("1");
            verifierDatesDeValeur(st);
        }
    }

    @Test
    @DisplayName("V118 : un encaissement déjà saisi n'est pas recréé")
    void sansDoublon() throws Exception {
        String url = baseJetable();
        migrer(url, "117");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererMarche(st, "04/2023/DRETLO");
            insererDecompte(st, "2024-05-28", "13850000", "Avance saisie à la main", "Marche: 04/2023/DRETLO");
        }

        migrer(url, null);

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*)" + NOUVEAUX)).isEqualTo("20");
            assertThat(texte(st, "SELECT libelle" + NOUVEAUX + " AND montant = 13850000")).isEqualTo("Avance saisie à la main");
        }
    }

    @Test
    @DisplayName("V118 : sans effet si le marché 2 n'est pas GUERCIF-NADOR")
    void sansEffetSurUnAutreMarche() throws Exception {
        String url = baseJetable();
        migrer(url, "117");
        try (var c = connexion(url); Statement st = c.createStatement()) {
            insererMarche(st, "AUTRE");
        }

        migrer(url, null);

        try (var c = connexion(url); Statement st = c.createStatement()) {
            assertThat(texte(st, "SELECT count(*) FROM decompte")).isEqualTo("0");
        }
    }

    /** Chaque date de valeur est le jour ouvré suivant, d'après le calendrier des jours fériés de l'application. */
    private void verifierDatesDeValeur(Statement st) throws SQLException {
        CalendrierJoursFeries calendrier = joursNonOuvres.chargerCalendrier();
        try (ResultSet rs = st.executeQuery("SELECT date_operation, date_valeur" + NOUVEAUX)) {
            while (rs.next()) {
                LocalDate operation = rs.getObject(1, LocalDate.class);
                LocalDate attendue = operation.plusDays(1);
                while (attendue.getDayOfWeek() == DayOfWeek.SATURDAY || attendue.getDayOfWeek() == DayOfWeek.SUNDAY
                        || calendrier.estFerie(attendue)) {
                    attendue = attendue.plusDays(1);
                }
                assertThat(rs.getObject(2, LocalDate.class)).as("valeur de l'opération du %s", operation).isEqualTo(attendue);
            }
        }
    }

    private static void insererMarche(Statement st, String numero) throws SQLException {
        st.execute("INSERT INTO banque (id, nom, numero_compte, agence, address, devise, logo_data, date_creation, date_modification) "
                + "OVERRIDING SYSTEM VALUE VALUES (3, 'BMCI', '1', 'A', 'A', 'MAD', '', '2025-10-30', '2025-10-30')");
        st.execute("INSERT INTO marches (id, nom, numero, maitre_douvrage, montant, banque_id, actif, created_at, modified_at) "
                + "OVERRIDING SYSTEM VALUE VALUES (2, 'GUERCIF-NADOR', '" + numero + "', 'ADM', 1029383907.60, 3, true, "
                + "'2025-10-30', '2025-10-30')");
    }

    private static void insererDecompte(Statement st, String date, String montant, String libelle, String observation)
            throws SQLException {
        st.execute("INSERT INTO decompte (banque_encaissement_id, marche_id, montant, date_emission, date_operation, "
                + "date_valeur, libelle, observation, status) VALUES (3, 2, " + montant + ", '" + date + "', '" + date + "', '"
                + date + "', '" + libelle + "', '" + observation + "', 'PAYE')");
    }
}
