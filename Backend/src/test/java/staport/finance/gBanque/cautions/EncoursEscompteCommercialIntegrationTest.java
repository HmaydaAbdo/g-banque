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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Encours de l'Escompte Commercial à une date D (GBAN-48) : un LCN réglé consomme la ligne de sa date de valeur à son
 * échéance incluse ; en prévisionnel, un LCN en cours compte de son émission à son échéance incluse ; un LCN annulé jamais.
 */
class EncoursEscompteCommercialIntegrationTest extends AbstractIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private BanqueRepository banqueRepository;
    @Autowired private EncoursCalculatorService calculateur;

    private long banqueId;
    private long ligneId;
    private int numero;

    @BeforeEach
    void preparer() {
        jdbc.update("DELETE FROM lcns WHERE banque_id IN (SELECT id FROM banque WHERE nom = 'EncEscBanque')");
        jdbc.update("DELETE FROM ligne_fonctionnelle WHERE banque_id IN (SELECT id FROM banque WHERE nom = 'EncEscBanque')");
        jdbc.update("DELETE FROM banque WHERE nom = 'EncEscBanque'");
        banqueId = jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'EESC1', 'Agence', 'EncEscBanque', 'Adresse', 'MAD', decode('00', 'hex')) "
                + "RETURNING id", Long.class);
        jdbc.update("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, 'ESC_COM', 'GENERALE', 'essai', 'Escompte Commercial') ON CONFLICT DO NOTHING");
        long nature = jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code = 'ESC_COM'", Long.class);
        ligneId = jdbc.queryForObject("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banqueId + ", " + nature + ", true, DATE '2026-01-01', DATE '2030-12-31', 4, "
                + "1000000, now(), now()) RETURNING id", Long.class);
    }

    private void lcn(String montant, String statut, String emission, String valeur, String echeance) {
        jdbc.update("INSERT INTO lcns (banque_id, numero, montant, date_emission, date_valeur, date_echeance, beneficiaire, libelle, observation, "
                + "statut, type, nature_lcn, ligne_fonctionnelle_id) VALUES (" + banqueId + ", 'N" + (++numero) + "', " + montant + ", DATE '"
                + emission + "', " + (valeur == null ? "NULL" : "DATE '" + valeur + "'") + ", DATE '" + echeance + "', 'T', 'L', 'O', '" + statut
                + "', 'ENCAISSEMENT', 'ESCOMPTE', " + ligneId + ")");
    }

    private BigDecimal encours(String date, boolean payeSeulement) {
        Banque banque = banqueRepository.findById(banqueId).orElseThrow();
        return calculateur.calculateEncours(ligneId, "ESC_COM", List.of(), banque, LocalDate.parse(date), payeSeulement);
    }

    @Test
    @DisplayName("Payé uniquement : un LCN réglé compte de sa date de valeur à son échéance incluse, plus le lendemain")
    void lcnRegle() {
        lcn("1000", "REGLE", "2026-03-01", "2026-03-05", "2026-04-10");

        assertThat(encours("2026-03-04", true)).isEqualByComparingTo("0");
        assertThat(encours("2026-03-05", true)).isEqualByComparingTo("1000");
        assertThat(encours("2026-04-10", true)).isEqualByComparingTo("1000");
        assertThat(encours("2026-04-11", true)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Prévisionnel : un LCN en cours compte de son émission à son échéance ; en « payé uniquement » il ne compte pas")
    void lcnEnCours() {
        lcn("500", "ENCOURS", "2026-03-01", null, "2026-04-10");

        assertThat(encours("2026-02-28", false)).isEqualByComparingTo("0");
        assertThat(encours("2026-03-01", false)).isEqualByComparingTo("500");
        assertThat(encours("2026-04-11", false)).isEqualByComparingTo("0");
        assertThat(encours("2026-03-15", true)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Un LCN annulé ne compte jamais ; les montants s'additionnent")
    void annuleEtSomme() {
        lcn("1000", "REGLE", "2026-03-01", "2026-03-05", "2026-04-10");
        lcn("500", "ENCOURS", "2026-03-01", null, "2026-04-10");
        lcn("700", "ANNULE", "2026-03-01", null, "2026-04-10");

        assertThat(encours("2026-03-20", false)).isEqualByComparingTo("1500");
        assertThat(encours("2026-03-20", true)).isEqualByComparingTo("1000");
    }
}
