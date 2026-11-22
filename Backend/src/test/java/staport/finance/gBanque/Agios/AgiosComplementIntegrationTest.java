package staport.finance.gBanque.Agios;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.exceptions.AgiosNotFoundException;
import staport.finance.gBanque.Agios.service.AgiosEscompteLcnService;
import staport.finance.gBanque.Agios.service.AgiosService;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-25 : « Ajouter un complément » depuis la ligne d'un agios calculé déjà facturé, quel que soit son type. */
class AgiosComplementIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 900501L;
    private static final long FC_PAYE = 900501L;
    private static final long FACTORING_PAYE = 900502L;
    private static final long LCN_PAYE = 900503L;
    private static final long REMBOURSEMENT_PAYE = 900504L;
    private static final long FC_PREVU = 900505L;
    private static final long SAISIE_MANUELLE = 900506L;
    private static final long COMPLEMENT_EXISTANT = 900507L;
    private static final long LCN_PREVU_AVEC_COMPLEMENT = 900508L;
    private static final long LCN_ID_PREVU = 900508L;

    @Autowired private AgiosService agiosService;
    @Autowired private AgiosEscompteLcnService agiosEscompteLcnService;
    @Autowired private JdbcTemplate jdbc;

    private static AgiosComplementRequestDto saisie(String montant) {
        return new AgiosComplementRequestDto("Complément", "Revérification du calcul", new BigDecimal(montant), LocalDate.of(2026, 11, 20));
    }

    @Test
    @DisplayName("Un complément reprend banque, type, périodicité, période et année du principal, et naît « à payer » avec son facturé")
    void complementSurUnAgiosPeriodique() {
        preparerDonnees();

        AgiosResponseDto complement = agiosService.creerComplement(FC_PAYE, saisie("1250.50"));

        assertThat(complement.agiosPrincipalId()).isEqualTo(FC_PAYE);
        assertThat(complement.banqueId()).isEqualTo(BANQUE);
        assertThat(complement.typeAgios()).isEqualTo(TypeAgios.FACILITE_CAISSE);
        assertThat(complement.periodicite()).isEqualTo("TRIMESTRIEL");
        assertThat(complement.periodeNumero()).isEqualTo(3);
        assertThat(complement.annee()).isEqualTo(2026);
        assertThat(complement.status()).isEqualTo(Status.PREVU);
        assertThat(complement.montantFacture()).isEqualByComparingTo("1250.50");
        assertThat(complement.montantCalcule()).as("seul le principal porte le calculé").isNull();
        assertThat(complement.libelle()).isEqualTo("Complément");
        assertThat(complement.dateEmission()).isEqualTo(LocalDate.of(2026, 11, 20));

        AgiosResponseDto principal = agiosService.getById(FC_PAYE);
        assertThat(principal.montantComplements()).isEqualByComparingTo("1250.50");
        assertThat(principal.ecart()).as("facturé 1 000 + complément 1 250,50 − calculé 900").isEqualByComparingTo("1350.50");
    }

    @Test
    @DisplayName("Un complément s'ajoute aussi à un factoring mensuel, à un agios de LCN et à un agios de remboursement")
    void complementSurFactoringLcnEtRemboursement() {
        preparerDonnees();

        AgiosResponseDto factoring = agiosService.creerComplement(FACTORING_PAYE, saisie("10.00"));
        assertThat(factoring.typeAgios()).isEqualTo(TypeAgios.FACTORING);
        assertThat(factoring.periodicite()).isEqualTo("MENSUEL");
        assertThat(factoring.periodeNumero()).isEqualTo(10);

        AgiosResponseDto lcn = agiosService.creerComplement(LCN_PAYE, saisie("20.00"));
        assertThat(lcn.typeAgios()).isEqualTo(TypeAgios.ESCOMPTE_LCN);
        assertThat(lcn.periodicite()).isEqualTo("PAR_LCN");
        assertThat(lcn.periodeNumero()).isNull();
        assertThat(lcn.lcnId()).as("le complément n'est pas lié à la LCN").isNull();
        assertThat(lcn.individuel()).isFalse();

        AgiosResponseDto remboursement = agiosService.creerComplement(REMBOURSEMENT_PAYE, saisie("30.00"));
        assertThat(remboursement.typeAgios()).isEqualTo(TypeAgios.PREFINANCEMENT);
        assertThat(remboursement.periodicite()).isEqualTo("PAR_REMBOURSEMENT");
        assertThat(remboursement.prefinancementId()).isNull();
        assertThat(remboursement.individuel()).isFalse();
    }

    @Test
    @DisplayName("Sont refusés : un principal non facturé, une saisie manuelle, un complément, un agios inconnu")
    void principalsRefuses() {
        preparerDonnees();

        assertThatThrownBy(() -> agiosService.creerComplement(FC_PREVU, saisie("5.00")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("rapprochez d'abord");
        assertThatThrownBy(() -> agiosService.creerComplement(SAISIE_MANUELLE, saisie("5.00")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("saisie manuelle");
        assertThatThrownBy(() -> agiosService.creerComplement(COMPLEMENT_EXISTANT, saisie("5.00")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("déjà un complément");
        assertThatThrownBy(() -> agiosService.creerComplement(999_999_999L, saisie("5.00")))
                .isInstanceOf(AgiosNotFoundException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE banque_id = ? AND agios_principal_id IS NOT NULL", Integer.class, BANQUE))
                .as("seuls les deux compléments préexistants").isEqualTo(2);
    }

    @Test
    @DisplayName("Un agios qui a des compléments ne se supprime pas ; le complément, lui, se supprime tant qu'il est à payer")
    void suppressionDuPrincipalEtDuComplement() {
        preparerDonnees();
        AgiosResponseDto complement = agiosService.creerComplement(FC_PAYE, saisie("5.00"));

        jdbc.update("UPDATE agios SET status = 'PREVU' WHERE id = ?", FC_PAYE);
        assertThatThrownBy(() -> agiosService.deleteAgios(FC_PAYE))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("compléments");

        agiosService.deleteAgios(complement.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE id = ?", Integer.class, complement.id())).isZero();
        agiosService.deleteAgios(FC_PAYE);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE id = ?", Integer.class, FC_PAYE)).isZero();
    }

    @Test
    @DisplayName("L'annulation de la transaction d'une LCN est refusée tant que l'agios de la LCN a des compléments")
    void annulationDeLaLcnRefuseeSiComplements() {
        preparerDonnees();

        assertThatThrownBy(() -> agiosEscompteLcnService.supprimerSiNonFacture(new AgiosEscompteLcnService.ReferenceLcn(LCN_ID_PREVU)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("compléments");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE id = ?", Integer.class, LCN_PREVU_AVEC_COMPLEMENT))
                .as("l'agios de la LCN est conservé").isEqualTo(1);
    }

    private void preparerDonnees() {
        jdbc.update("DELETE FROM agios WHERE banque_id = ? AND agios_principal_id IS NOT NULL", BANQUE);
        jdbc.update("DELETE FROM agios WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM banque WHERE id = ?", BANQUE);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + BANQUE + ", now(), now(), 'IT-COMPL-" + BANQUE + "', 'AGENCE', 'BANQUE COMPLEMENT', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                st.execute(periodique(FC_PAYE, "PAYE", "FACILITE_CAISSE", "TRIMESTRIEL", 3, "900.00", "1000.00"));
                st.execute(periodique(FACTORING_PAYE, "PAYE", "FACTORING", "MENSUEL", 10, "50.00", "55.00"));
                st.execute(periodique(FC_PREVU, "PREVU", "FACILITE_CAISSE", "TRIMESTRIEL", 4, "100.00", null));
                st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, montant_facture) VALUES ("
                        + SAISIE_MANUELLE + ", " + BANQUE + ", 'PAYE', 'Saisie', 'Saisie', '2026-10-01', 80.00)");
                st.execute(individuel(LCN_PAYE, "PAYE", "ESCOMPTE_LCN", "PAR_LCN", "lcn_id", 900503L, "568.34", "570.00"));
                st.execute(individuel(REMBOURSEMENT_PAYE, "PAYE", "PREFINANCEMENT", "PAR_REMBOURSEMENT", "prefinancement_id", 900504L, "300.00", "310.00"));
                st.execute(individuel(LCN_PREVU_AVEC_COMPLEMENT, "PREVU", "ESCOMPTE_LCN", "PAR_LCN", "lcn_id", LCN_ID_PREVU, "100.00", null));
                st.execute(complement(COMPLEMENT_EXISTANT, FC_PREVU, "FACILITE_CAISSE", "TRIMESTRIEL", "4"));
                st.execute(complement(LCN_PREVU_AVEC_COMPLEMENT + 1, LCN_PREVU_AVEC_COMPLEMENT, "ESCOMPTE_LCN", "PAR_LCN", "NULL"));
                st.execute("SET session_replication_role = origin");
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
    }

    private static String periodique(long id, String statut, String type, String periodicite, int periode, String calcule, String facture) {
        return "INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, periode_numero, annee, "
                + "montant_calcule, montant_facture) VALUES (" + id + ", " + BANQUE + ", '" + statut + "', 'Agios " + id + "', 'Agios " + id
                + "', '2026-09-30', '" + type + "', '" + periodicite + "', " + periode + ", 2026, " + calcule + ", " + (facture == null ? "NULL" : facture) + ")";
    }

    private static String individuel(long id, String statut, String type, String periodicite, String colonneLien, long lien, String calcule,
                                     String facture) {
        return "INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, annee, " + colonneLien
                + ", taux_annuel, taux_tva_calcul, montant_calcule_ht, montant_calcule, montant_facture) VALUES (" + id + ", " + BANQUE + ", '"
                + statut + "', 'Agios " + id + "', 'Agios " + id + "', '2026-10-01', '" + type + "', '" + periodicite + "', 2026, " + lien
                + ", 6.00, 10, 500.00, " + calcule + ", " + (facture == null ? "NULL" : facture) + ")";
    }

    private static String complement(long id, long principal, String type, String periodicite, String periode) {
        return "INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, periode_numero, annee, "
                + "montant_facture, agios_principal_id) VALUES (" + id + ", " + BANQUE + ", 'PREVU', 'Complément " + id + "', 'Complément " + id
                + "', '2026-10-15', '" + type + "', '" + periodicite + "', " + periode + ", 2026, 12.00, " + principal + ")";
    }
}
