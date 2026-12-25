package staport.finance.gBanque.leasing.endettement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.leasing.echeancesLeasing.enums.StatutEcheanceLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.repositories.EcheanceLeasingRepository;
import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.LigneEndettementDTO;
import staport.finance.gBanque.leasing.endettement.dto.PeriodeEndettementDTO;
import staport.finance.gBanque.leasing.endettement.services.EndettementLeasingExportService;
import staport.finance.gBanque.leasing.endettement.services.EndettementLeasingService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** GBAN-101 : enchaînement mois par mois, cumul de départ et total, sans base de données. */
@ExtendWith(MockitoExtension.class)
class EndettementLeasingServiceTest {

    @Mock private EcheanceLeasingRepository repository;
    @Mock private EndettementLeasingExportService exportService;

    private EndettementLeasingService service;

    @BeforeEach
    void preparer() {
        service = new EndettementLeasingService(repository, exportService);
    }

    @Test
    @DisplayName("Endettement du mois = mois précédent − prélèvement + investissement, à partir du cumul")
    void enchainementDepuisLeCumul() {
        donnees(2025, 2026, "1000.00", "400.50",
                List.of(ligne(2026, 1, "50.25"), ligne(2026, 3, "100.00")), List.<Object[]>of(ligne(2026, 3, "700.00")));

        EndettementLeasingDTO tableau = service.calculer(new PeriodeEndettementDTO(2026, 2026));

        assertThat(tableau.cumul()).isEqualTo(attendue("Cumul 2025", "400.50", "1000.00", "599.50"));
        assertThat(tableau.mois()).hasSize(12);
        assertThat(tableau.mois().get(0).libelle()).isEqualTo("Janvier 2026");
        assertThat(tableau.mois().get(0).endettement()).isEqualByComparingTo("549.25");
        assertThat(tableau.mois().get(1).libelle()).isEqualTo("Février 2026");
        assertThat(tableau.mois().get(1).prelevement()).isEqualByComparingTo("0");
        assertThat(tableau.mois().get(1).endettement()).isEqualByComparingTo("549.25");
        assertThat(tableau.mois().get(2)).isEqualTo(attendue("Mars 2026", "100.00", "700.00", "1149.25"));
        assertThat(tableau.mois().get(11).libelle()).isEqualTo("Décembre 2026");
        assertThat(tableau.mois().get(11).endettement()).isEqualByComparingTo("1149.25");
        assertThat(tableau.total()).isEqualTo(new LigneEndettementDTO("Total 2026",
                new BigDecimal("150.25"), new BigDecimal("700.00"), null));
    }

    @Test
    @DisplayName("Montants fictifs avec centimes : cumul 2025, janvier et décembre 2026, total 2026")
    void montantsAvecCentimes() {
        donnees(2025, 2026, "3000000.73", "1000000.63",
                List.of(ligne(2026, 1, "100000.86"), ligne(2026, 2, "1200000.40"), ligne(2026, 12, "150000.61")),
                List.of(ligne(2026, 1, "500000.13"), ligne(2026, 2, "2000000.66"), ligne(2026, 12, "50000.13")));

        EndettementLeasingDTO tableau = service.calculer(new PeriodeEndettementDTO(2026, 2026));

        assertThat(tableau.cumul().endettement()).isEqualByComparingTo("2000000.10");
        assertThat(tableau.mois().get(0).endettement()).isEqualByComparingTo("2399999.37");
        assertThat(tableau.mois().get(11).endettement()).isEqualByComparingTo("3099999.15");
        assertThat(tableau.total().prelevement()).isEqualByComparingTo("1450001.87");
        assertThat(tableau.total().investissement()).isEqualByComparingTo("2550000.92");
        assertThat(tableau.total().endettement()).isNull();
    }

    @Test
    @DisplayName("Plage d'années : une ligne par mois sans coupure, décembre se reporte sur janvier")
    void plageDAnnees() {
        donnees(2025, 2028, "0", "0", List.<Object[]>of(ligne(2027, 1, "30.00")), List.<Object[]>of(ligne(2026, 12, "100.00")));

        EndettementLeasingDTO tableau = service.calculer(new PeriodeEndettementDTO(2026, 2028));

        assertThat(tableau.mois()).hasSize(36);
        assertThat(tableau.mois().get(11).endettement()).isEqualByComparingTo("100.00");
        assertThat(tableau.mois().get(12).libelle()).isEqualTo("Janvier 2027");
        assertThat(tableau.mois().get(12).endettement()).isEqualByComparingTo("70.00");
        assertThat(tableau.mois().get(35).libelle()).isEqualTo("Décembre 2028");
        assertThat(tableau.total().libelle()).isEqualTo("Total 2026 à 2028");
    }

    @Test
    @DisplayName("Une année de fin antérieure à l'année de début est refusée")
    void plageInversee() {
        assertThatThrownBy(() -> service.calculer(new PeriodeEndettementDTO(2027, 2026)))
                .isInstanceOf(ValidationException.class)
                .hasMessage("L'année de fin doit être supérieure ou égale à l'année de début.");
        verifyNoInteractions(repository);
    }

    private void donnees(int anneeCumul, int anneeFin, String investi, String regle,
                         List<Object[]> prelevements, List<Object[]> investissements) {
        LocalDate cumul = LocalDate.of(anneeCumul, 12, 31);
        LocalDate debut = cumul.plusDays(1);
        LocalDate fin = LocalDate.of(anneeFin, 12, 31);
        when(repository.sumMontantTTCContratsCommencesAu(cumul)).thenReturn(new BigDecimal(investi));
        when(repository.sumMontantTTCEchuContratsCommencesAu(cumul, StatutEcheanceLeasing.PAYE)).thenReturn(new BigDecimal(regle));
        when(repository.sumMontantTTCParMoisEcheance(debut, fin)).thenReturn(prelevements);
        when(repository.sumMontantTTCParMoisDebutContrat(debut, fin)).thenReturn(investissements);
    }

    private static Object[] ligne(int annee, int mois, String montant) {
        return new Object[]{annee, mois, new BigDecimal(montant)};
    }

    private static LigneEndettementDTO attendue(String libelle, String prelevement, String investissement, String endettement) {
        return new LigneEndettementDTO(libelle, new BigDecimal(prelevement), new BigDecimal(investissement), new BigDecimal(endettement));
    }
}
