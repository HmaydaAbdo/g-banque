package staport.finance.gBanque.Agios;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosJournalierResponseDto;
import staport.finance.gBanque.Agios.exceptions.AgiosNotFoundException;
import staport.finance.gBanque.Agios.service.AgiosService;

import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-24 : le détail journalier se lit depuis l'agios (agios_journalier.agios_id). */
class AgiosDetailJournalierIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 900401L;
    private static final long AGIOS_AVEC_JOURS = 900401L;
    private static final long AGIOS_AUTRE = 900402L;
    private static final long AGIOS_SANS_JOUR = 900403L;

    @Autowired private AgiosService agiosService;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("Les jours de l'agios sont retournés par date croissante, sans ceux d'un autre agios")
    void retourneLesJoursDeLAgiosTriesParDate() {
        preparerDonnees();

        List<AgiosJournalierResponseDto> jours = agiosService.getDetailJournalier(AGIOS_AVEC_JOURS);

        assertThat(jours).extracting(AgiosJournalierResponseDto::dateValeur)
                .containsExactly(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 3));
        AgiosJournalierResponseDto premier = jours.get(0);
        assertThat(premier.banqueId()).isEqualTo(BANQUE);
        assertThat(premier.banqueNom()).isEqualTo("BANQUE DETAIL");
        assertThat(premier.soldeJournalier()).isEqualByComparingTo("-1000.00");
        assertThat(premier.baseCalcul()).isEqualByComparingTo("1000.00");
        assertThat(premier.tauxApplique()).isEqualByComparingTo("9.5000");
        assertThat(premier.agiosHT()).isEqualByComparingTo("0.26");
        assertThat(premier.tva()).isEqualByComparingTo("0.03");
        assertThat(premier.agiosTTC()).isEqualByComparingTo("0.29");
        assertThat(premier.marcheId()).isNull();
    }

    @Test
    @DisplayName("Un agios sans calcul journalier donne une liste vide ; un agios inconnu est refusé")
    void agiosSansJourEtAgiosInconnu() {
        preparerDonnees();

        assertThat(agiosService.getDetailJournalier(AGIOS_SANS_JOUR)).isEmpty();
        assertThatThrownBy(() -> agiosService.getDetailJournalier(999_999_999L)).isInstanceOf(AgiosNotFoundException.class);
    }

    private void preparerDonnees() {
        jdbc.update("DELETE FROM agios_journalier WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM agios WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM banque WHERE id = ?", BANQUE);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + BANQUE + ", now(), now(), 'IT-DETAIL-" + BANQUE + "', 'AGENCE', 'BANQUE DETAIL', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                agios(st, AGIOS_AVEC_JOURS);
                agios(st, AGIOS_AUTRE);
                agios(st, AGIOS_SANS_JOUR);
                // Insérés dans le désordre : le tri par date doit les remettre en ordre.
                jour(st, AGIOS_AVEC_JOURS, "2026-10-03");
                jour(st, AGIOS_AVEC_JOURS, "2026-10-01");
                jour(st, AGIOS_AVEC_JOURS, "2026-10-02");
                jour(st, AGIOS_AUTRE, "2026-10-04");
                st.execute("SET session_replication_role = origin");
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
    }

    private static void agios(Statement st, long id) throws java.sql.SQLException {
        st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, "
                + "periode_numero, annee, montant_calcule) VALUES (" + id + ", " + BANQUE + ", 'PREVU', 'Agios " + id + "', 'Agios "
                + id + "', '2026-12-31', 'FACILITE_CAISSE', 'TRIMESTRIEL', 4, 2026, 100)");
    }

    private static void jour(Statement st, long agiosId, String date) throws java.sql.SQLException {
        st.execute("INSERT INTO agios_journalier (type_agios, date_valeur, banque_id, solde_journalier, base_calcul, taux_applique, "
                + "agios_ht, tva, agios_ttc, date_calcul, nb_recalculs, agios_id) VALUES ('FACILITE_CAISSE', '" + date + "', " + BANQUE
                + ", -1000.00, 1000.00, 9.5, 0.26, 0.03, 0.29, now(), 0, " + agiosId + ")");
    }
}
