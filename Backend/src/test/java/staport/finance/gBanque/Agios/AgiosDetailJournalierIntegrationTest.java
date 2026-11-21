package staport.finance.gBanque.Agios;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosFicheCalculResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosJournalierResponseDto;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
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
    private static final long AGIOS_LCN = 900404L;
    private static final long LCN = 900404L;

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

    @Test
    @DisplayName("Fiche de calcul d'une LCN escomptée : période valeur→échéance (bornes incluses), jours, base, taux et montants de l'agios")
    void ficheDeCalculLcn() {
        preparerDonnees();

        AgiosFicheCalculResponseDto fiche = agiosService.getFicheCalcul(AGIOS_LCN);

        assertThat(fiche.periodicite()).isEqualTo("PAR_LCN");
        assertThat(fiche.origine()).isEqualTo("LCN n° LCN-IT-1");
        assertThat(fiche.debut()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(fiche.fin()).isEqualTo(LocalDate.of(2026, 10, 31));
        assertThat(fiche.jours()).as("valeur et échéance comptées").isEqualTo(31);
        assertThat(fiche.base()).isEqualByComparingTo("100000.00");
        assertThat(fiche.tauxAnnuel()).isEqualByComparingTo("6.00");
        assertThat(fiche.interetsHt()).isEqualByComparingTo("516.67");
        assertThat(fiche.tva()).isEqualByComparingTo("51.67");
        assertThat(fiche.totalTtc()).isEqualByComparingTo("568.34");
    }

    @Test
    @DisplayName("Un agios qui n'est ni sur LCN ni sur remboursement n'a pas de fiche de calcul")
    void ficheRefuseePourUnAgiosPeriodique() {
        preparerDonnees();

        assertThatThrownBy(() -> agiosService.getFicheCalcul(AGIOS_AVEC_JOURS)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> agiosService.getFicheCalcul(999_999_999L)).isInstanceOf(AgiosNotFoundException.class);
    }

    private void preparerDonnees() {
        jdbc.update("DELETE FROM agios_journalier WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM agios WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM lcns WHERE id = ?", LCN);
        jdbc.update("DELETE FROM banque WHERE id = ?", BANQUE);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + BANQUE + ", now(), now(), 'IT-DETAIL-" + BANQUE + "', 'AGENCE', 'BANQUE DETAIL', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                agios(st, AGIOS_AVEC_JOURS);
                agios(st, AGIOS_AUTRE);
                agios(st, AGIOS_SANS_JOUR);
                st.execute("INSERT INTO lcns (id, banque_id, numero, montant, date_emission, date_valeur, date_echeance, beneficiaire, libelle, "
                        + "observation, statut, type, nature_lcn) VALUES (" + LCN + ", " + BANQUE + ", 'LCN-IT-1', 100000.00, '2026-10-01', "
                        + "'2026-10-01', '2026-10-31', 'B', 'L', 'O', 'REGLE', 'DECAISSEMENT', 'ESCOMPTE')");
                st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, annee, "
                        + "lcn_id, taux_annuel, taux_tva_calcul, montant_calcule_ht, montant_calcule) VALUES (" + AGIOS_LCN + ", " + BANQUE
                        + ", 'PREVU', 'Agios LCN', 'Agios LCN', '2026-10-01', 'ESCOMPTE_LCN', 'PAR_LCN', 2026, " + LCN
                        + ", 6.00, 10, 516.67, 568.34)");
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
