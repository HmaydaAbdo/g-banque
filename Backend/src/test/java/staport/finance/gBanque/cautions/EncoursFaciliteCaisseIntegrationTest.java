package staport.finance.gBanque.cautions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.repositories.BanqueRepository;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.EncoursCalculatorService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Encours de la Facilité de Caisse à une date passée (GBAN-48) : solde de début du rapprochement du mois de la date,
 * plus les transactions de ce rapprochement dont la date de valeur est ≤ date.
 */
class EncoursFaciliteCaisseIntegrationTest extends AbstractIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private BanqueRepository banqueRepository;
    @Autowired private EncoursCalculatorService calculateur;

    /** Une opération n'a qu'une transaction (index unique source/référent, GBAN-42) : un référent distinct par transaction. */
    private static final AtomicLong prochainReferent = new AtomicLong(7_000_000);

    private long banqueId;

    @BeforeEach
    void preparer() {
        jdbc.update("DELETE FROM transaction WHERE banque_id IN (SELECT id FROM banque WHERE nom = 'EncFcBanque')");
        jdbc.update("DELETE FROM rapprochement WHERE banque_id IN (SELECT id FROM banque WHERE nom = 'EncFcBanque')");
        jdbc.update("DELETE FROM banque WHERE nom = 'EncFcBanque'");
        banqueId = jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'EFC1', 'Agence', 'EncFcBanque', 'Adresse', 'MAD', decode('00', 'hex')) "
                + "RETURNING id", Long.class);
    }

    private long rapprochement(String mois, String soldeDebut, String statut) {
        return jdbc.queryForObject("INSERT INTO rapprochement (banque_id, solde_debut, statut, date_rapprochement, created_at, updated_at) "
                + "VALUES (" + banqueId + ", " + soldeDebut + ", '" + statut + "', DATE '" + mois + "', now(), now()) RETURNING id", Long.class);
    }

    private void transaction(long rapprochement, String debit, String credit, String dateValeur) {
        jdbc.update("INSERT INTO transaction (rapprochement_id, transaction_source, referent, banque_id, debit, credit, date_valeur, "
                + "date_operations, date_emission, libelle, observation, created_at, updated_at) VALUES (" + rapprochement + ", 'CHEQUE', " + prochainReferent.incrementAndGet() + ", "
                + banqueId + ", " + debit + ", " + credit + ", DATE '" + dateValeur + "', DATE '" + dateValeur + "', DATE '" + dateValeur
                + "', 'op', 'op', now(), now())");
    }

    private BigDecimal encoursAu(LocalDate date) {
        Banque banque = banqueRepository.findById(banqueId).orElseThrow();
        return calculateur.calculateEncours(1L, "FC", List.of(), banque, date, true);
    }

    @Test
    @DisplayName("Date passée : solde de début du mois + transactions de date de valeur ≤ date, dans le rapprochement du mois")
    void soldeALaDate() {
        long janvier = rapprochement("2026-01-01", "1000.00", "CLOTURE_DEFINITIVE");
        transaction(janvier, "200.00", "0", "2026-01-10");
        transaction(janvier, "0", "50.00", "2026-01-20");
        transaction(janvier, "300.00", "0", "2026-01-28");

        assertThat(encoursAu(LocalDate.of(2026, 1, 5))).isEqualByComparingTo("1000.00");
        assertThat(encoursAu(LocalDate.of(2026, 1, 10))).isEqualByComparingTo("800.00");
        assertThat(encoursAu(LocalDate.of(2026, 1, 25))).isEqualByComparingTo("850.00");
        assertThat(encoursAu(LocalDate.of(2026, 1, 31))).isEqualByComparingTo("550.00");
    }

    @Test
    @DisplayName("Date sans rapprochement pour son mois (avant l'historique) : encours vide")
    void sansRapprochement() {
        rapprochement("2026-01-01", "1000.00", "CLOTURE_DEFINITIVE");

        assertThat(encoursAu(LocalDate.of(2025, 12, 31))).isNull();
    }

    @Test
    @DisplayName("Aujourd'hui : solde actuel de la banque (rapprochement en cours), inchangé")
    void aujourdhui() {
        long enCours = rapprochement(LocalDate.now().withDayOfMonth(1).toString(), "500.00", "EN_COURS");
        transaction(enCours, "100.00", "0", LocalDate.now().toString());

        assertThat(encoursAu(LocalDate.now())).isEqualByComparingTo("400.00");
        assertThat(encoursAu(null)).isEqualByComparingTo("400.00");
    }
}
