package staport.finance.gBanque.cautions;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.demandesCaution.config.controllers.CourrierCautionConfigController;
import staport.finance.gBanque.demandesCaution.config.controllers.DemandeCautionParametresController;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.controllers.DemandeCautionController;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Page « Paramètres des cautions » (GBAN-80) : délai avant ouverture et adresses en copie lus par tout le module
 * Caution, modifiés par l'administrateur seul (audité) ; date souhaitée proposée et contrôlée avant l'ouverture.
 * Les contrôleurs sont appelés à travers leur proxy de sécurité ({@code @PreAuthorize}).
 */
class ParametresCautionIntegrationTest extends AbstractIntegrationTest {

    @Autowired private DemandeCautionParametresController parametres;
    @Autowired private CourrierCautionConfigController courrier;
    @Autowired private DemandeCautionController demandes;
    @Autowired private JdbcTemplate jdbc;

    /** Jours fériés écartés (GBAN-82) : les dates attendues ne dépendent que des week-ends. */
    @BeforeEach
    void sansJoursFeries() {
        jdbc.update("UPDATE fete_feriee SET active = false");
    }

    @AfterEach
    void retablir() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE demande_caution_parametres SET delai_jours_ouvres = 3 WHERE id = 1");
        jdbc.update("UPDATE fete_feriee SET active = true");
    }

    private static void connecter(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "testeur", null, Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    /** Prochain lundi dans au moins trois semaines : la date proposée est alors toujours le mercredi précédent. */
    private static LocalDate lundiLointain() {
        LocalDate date = LocalDate.now().plusWeeks(3);
        while (date.getDayOfWeek() != DayOfWeek.MONDAY) date = date.plusDays(1);
        return date;
    }

    @Test
    @DisplayName("Délai : 3 jours ouvrés par défaut, lu par Finance et Marchés, modifié par l'administrateur seul et audité")
    void delaiDroitsEtAudit() {
        connecter("DEPT_MARCHES:MEMBER");
        assertThat(parametres.getParametres().delaiJoursOuvres()).isEqualTo(3);
        connecter("DEPT_Finance:DIRECTOR");
        assertThat(parametres.getParametres().delaiJoursOuvres()).isEqualTo(3);
        assertThatThrownBy(() -> parametres.modifierDelai(new DelaiOuvertureRequestDto(5))).isInstanceOf(AccessDeniedException.class);
        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> parametres.getParametres()).isInstanceOf(AccessDeniedException.class);

        long revisionsAvant = jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution_parametres_aud", Long.class);
        connecter("SYSTEM_ADMIN");
        assertThat(parametres.modifierDelai(new DelaiOuvertureRequestDto(5)).delaiJoursOuvres()).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT delai_jours_ouvres FROM demande_caution_parametres WHERE id = 1", Integer.class)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution_parametres_aud WHERE delai_jours_ouvres = 5", Long.class))
                .isGreaterThan(0);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution_parametres_aud", Long.class)).isGreaterThan(revisionsAvant);
    }

    @Test
    @DisplayName("Délai : entre 1 et 30 jours ouvrés")
    void delaiBornes() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertThat(validator.validate(new DelaiOuvertureRequestDto(0))).extracting(v -> v.getMessage())
                    .containsExactly("Le délai doit être d'au moins 1 jour ouvré.");
            assertThat(validator.validate(new DelaiOuvertureRequestDto(31))).extracting(v -> v.getMessage())
                    .containsExactly("Le délai ne peut pas dépasser 30 jours ouvrés.");
            assertThat(validator.validate(new DelaiOuvertureRequestDto(null))).isNotEmpty();
            assertThat(validator.validate(new DelaiOuvertureRequestDto(1))).isEmpty();
            assertThat(validator.validate(new DelaiOuvertureRequestDto(30))).isEmpty();
        }
    }

    @Test
    @DisplayName("Adresses en copie : lues par Finance et Marchés, modifiées par l'administrateur seul")
    void copiesCourrier() {
        connecter("DEPT_MARCHES:MEMBER");
        assertThat(courrier.getConfig().getStatusCode().is2xxSuccessful()).isTrue();
        assertThatThrownBy(() -> courrier.update(new CourrierCautionConfigRequestDto("a@staport.ma")))
                .isInstanceOf(AccessDeniedException.class);
        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> courrier.getConfig()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Date proposée : ouverture − délai en vigueur, recalculée quand l'administrateur change le délai")
    void propositionSuitLeDelai() {
        LocalDate lundi = lundiLointain();
        connecter("DEPT_MARCHES:MEMBER");
        DateSouhaiteeProposeeDto avec3 = demandes.proposerDateSouhaitee(lundi);
        assertThat(avec3.dateSouhaitee()).isEqualTo(lundi.minusDays(5));
        assertThat(avec3.urgente()).isFalse();
        assertThat(avec3.delaiJoursOuvres()).isEqualTo(3);

        connecter("SYSTEM_ADMIN");
        parametres.modifierDelai(new DelaiOuvertureRequestDto(1));
        connecter("DEPT_Finance:MEMBER");
        assertThat(demandes.proposerDateSouhaitee(lundi).dateSouhaitee()).isEqualTo(lundi.minusDays(3));

        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> demandes.proposerDateSouhaitee(lundi)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Date proposée déjà passée : jour ouvré suivant ou aujourd'hui, jamais dans le passé, demande urgente")
    void propositionTropTard() {
        connecter("DEPT_MARCHES:MEMBER");
        DateSouhaiteeProposeeDto demain = demandes.proposerDateSouhaitee(LocalDate.now().plusDays(1));
        assertThat(demain.urgente()).isTrue();
        assertThat(demain.dateSouhaitee()).isAfterOrEqualTo(LocalDate.now()).isBefore(LocalDate.now().plusDays(1));
    }

    @Test
    @DisplayName("La date souhaitée doit être antérieure à l'ouverture (le jour même est refusé)")
    void dateSouhaiteeAvantOuverture() {
        LocalDate ouverture = LocalDate.now().plusDays(10);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertThat(validator.validate(demande(ouverture, ouverture))).extracting(v -> v.getMessage())
                    .contains("La date souhaitée doit être antérieure à la date d'ouverture");
            assertThat(validator.validate(demande(ouverture.plusDays(1), ouverture))).extracting(v -> v.getMessage())
                    .contains("La date souhaitée doit être antérieure à la date d'ouverture");
            assertThat(validator.validate(demande(ouverture.minusDays(1), ouverture))).isEmpty();
        }
    }

    private static DemandeCautionCreateDto demande(LocalDate souhaitee, LocalDate ouverture) {
        return new DemandeCautionCreateDto("AO-PARAM-1", "Marché test", new BigDecimal("1000000.00"), TypeCautionDemande.PROVISOIRE,
                new BigDecimal("15000.00"), "Maître d'ouvrage", souhaitee, "Meknès", ouverture, null,
                ModeleCautionDemande.STANDARD, ModeDepotCaution.PHYSIQUE);
    }
}
