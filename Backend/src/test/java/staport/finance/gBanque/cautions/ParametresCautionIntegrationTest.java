package staport.finance.gBanque.cautions;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Bank.controller.BanqueController;
import staport.finance.gBanque.Bank.dtos.request.DemandeManuscriteRequest;
import staport.finance.gBanque.Bank.dtos.request.EmailsCourrierRequest;
import staport.finance.gBanque.cautions.commissions.config.controllers.CautionCommissionConfigController;
import staport.finance.gBanque.cautions.commissions.config.dtos.request.CautionCommissionConfigSearchCriteria;
import staport.finance.gBanque.demandesCaution.config.controllers.CourrierCautionConfigController;
import staport.finance.gBanque.demandesCaution.config.controllers.DemandeCautionParametresController;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.TauxTvaCommissionRequestDto;
import staport.finance.gBanque.demandesCaution.config.services.IDemandeCautionParametresService;
import staport.finance.gBanque.demandesCaution.config.services.JoursNonOuvresService;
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
 * Page « Paramètres des cautions » (GBAN-80, GBAN-83) : délai avant ouverture, adresses en copie, taux de TVA des
 * commissions et règles de commission lus par tout le module Caution, modifiés par l'administrateur seul (audité) ;
 * e-mails du courrier des banques modifiés par Finance ou l'administrateur ; date souhaitée proposée et contrôlée
 * avant l'ouverture.
 * Les contrôleurs sont appelés à travers leur proxy de sécurité ({@code @PreAuthorize}).
 */
class ParametresCautionIntegrationTest extends AbstractIntegrationTest {

    @Autowired private DemandeCautionParametresController parametres;
    @Autowired private CourrierCautionConfigController courrier;
    @Autowired private DemandeCautionController demandes;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JoursNonOuvresService joursNonOuvres;
    @Autowired private IDemandeCautionParametresService parametresService;
    @Autowired private BanqueController banques;
    @Autowired private CautionCommissionConfigController commissions;

    /** Jours fériés écartés (GBAN-82) : les dates attendues ne dépendent que des week-ends. */
    @BeforeEach
    void sansJoursFeries() {
        jdbc.update("UPDATE fete_feriee SET active = false");
        joursNonOuvres.reenregistrerAnnees();
    }

    @AfterEach
    void retablir() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE demande_caution_parametres SET delai_jours_ouvres = 3, taux_tva_commission = 10 WHERE id = 1");
        jdbc.update("DELETE FROM banque WHERE id = ?", BANQUE_COURRIER);
        jdbc.update("UPDATE fete_feriee SET active = true");
        joursNonOuvres.reenregistrerAnnees();
    }

    private static final long BANQUE_COURRIER = 990_831L;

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
        return new DemandeCautionCreateDto("AO-PARAM-1", "Marché test", new BigDecimal("1000000.00"), null, TypeCautionDemande.PROVISOIRE,
                new BigDecimal("15000.00"), "Maître d'ouvrage", souhaitee, "Meknès", ouverture, null,
                ModeleCautionDemande.STANDARD, ModeDepotCaution.PHYSIQUE);
    }

    @Test
    @DisplayName("Taux de TVA des commissions : 10 % au départ, lu par le module Caution, modifié par l'administrateur seul et audité")
    void tauxTvaCommission() {
        connecter("DEPT_MARCHES:MEMBER");
        assertThat(parametres.getParametres().tauxTvaCommission()).isEqualByComparingTo("10");
        connecter("DEPT_Finance:MEMBER");
        assertThatThrownBy(() -> parametres.modifierTauxTva(new TauxTvaCommissionRequestDto(new BigDecimal("20"))))
                .isInstanceOf(AccessDeniedException.class);

        connecter("SYSTEM_ADMIN");
        assertThat(parametres.modifierTauxTva(new TauxTvaCommissionRequestDto(new BigDecimal("20"))).tauxTvaCommission())
                .isEqualByComparingTo("20");
        assertThat(parametresService.tauxTvaCommission()).isEqualByComparingTo("0.20");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution_parametres_aud WHERE taux_tva_commission = 20",
                Long.class)).isPositive();

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            assertThat(validator.validate(new TauxTvaCommissionRequestDto(new BigDecimal("-1")))).isNotEmpty();
            assertThat(validator.validate(new TauxTvaCommissionRequestDto(new BigDecimal("100.01")))).isNotEmpty();
            assertThat(validator.validate(new TauxTvaCommissionRequestDto(new BigDecimal("10.555")))).isNotEmpty();
            assertThat(validator.validate(new TauxTvaCommissionRequestDto(null))).isNotEmpty();
            assertThat(validator.validate(new TauxTvaCommissionRequestDto(new BigDecimal("0")))).isEmpty();
        }
    }

    @Test
    @DisplayName("Demande remplie à la main (GBAN-96) : réglée par l'administrateur seul, visible dans le courrier aux banques, auditée")
    void demandeManuscriteDesBanques() {
        long banque = 990_832L;
        jdbc.update("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (?, now(), now(), 'IT-MANUSCRITE-832', 'AGENCE', 'BANQUE MANUSCRITE', 'ADRESSE', 'MAD', "
                + "decode('00', 'hex'))", banque);
        connecter("DEPT_Finance:DIRECTOR");
        assertThat(banques.listerEmailsCourrier()).anySatisfy(b -> {
            assertThat(b.banqueId()).isEqualTo(banque);
            assertThat(b.demandeManuscrite()).isFalse();
        });
        assertThatThrownBy(() -> banques.modifierDemandeManuscrite(banque, new DemandeManuscriteRequest(true)))
                .isInstanceOf(AccessDeniedException.class);
        connecter("DEPT_MARCHES:DIRECTOR");
        assertThatThrownBy(() -> banques.modifierDemandeManuscrite(banque, new DemandeManuscriteRequest(true)))
                .isInstanceOf(AccessDeniedException.class);

        connecter("SYSTEM_ADMIN");
        assertThat(banques.modifierDemandeManuscrite(banque, new DemandeManuscriteRequest(true)).demandeManuscrite()).isTrue();
        assertThat(jdbc.queryForObject("SELECT demande_manuscrite FROM banque WHERE id = ?", Boolean.class, banque)).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM banque_aud WHERE id = ?", Long.class, banque)).isPositive();
        assertThat(banques.modifierDemandeManuscrite(banque, new DemandeManuscriteRequest(false)).demandeManuscrite()).isFalse();
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(new DemandeManuscriteRequest(null))).isNotEmpty();
        }
    }

    @Test
    @DisplayName("E-mails du courrier des banques : lus par le module Caution, modifiés par Finance ou l'administrateur, audités")
    void emailsCourrierDesBanques() {
        jdbc.update("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (?, now(), now(), 'IT-COURRIER-831', 'AGENCE', 'BANQUE COURRIER', 'ADRESSE', 'MAD', "
                + "decode('00', 'hex'))", BANQUE_COURRIER);
        connecter("DEPT_MARCHES:MEMBER");
        assertThat(banques.listerEmailsCourrier()).anySatisfy(b -> {
            assertThat(b.banqueId()).isEqualTo(BANQUE_COURRIER);
            assertThat(b.emailsCourrier()).isNull();
        });
        assertThatThrownBy(() -> banques.modifierEmailsCourrier(BANQUE_COURRIER, new EmailsCourrierRequest("a@b.ma")))
                .isInstanceOf(AccessDeniedException.class);

        connecter("DEPT_Finance:MEMBER");
        assertThat(banques.modifierEmailsCourrier(BANQUE_COURRIER, new EmailsCourrierRequest(" cautions@banque.ma ; dg@banque.ma "))
                .emailsCourrier()).isEqualTo("cautions@banque.ma ; dg@banque.ma");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM banque_aud WHERE id = ?", Long.class, BANQUE_COURRIER)).isPositive();
        assertThat(banques.modifierEmailsCourrier(BANQUE_COURRIER, new EmailsCourrierRequest("  ")).emailsCourrier()).isNull();

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(new EmailsCourrierRequest("pas-une-adresse"))).isNotEmpty();
        }
        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> banques.listerEmailsCourrier()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Règles de commission sur cautions : lues par Finance et Marchés, modifiées par l'administrateur seul")
    void reglesDeCommission() {
        CautionCommissionConfigSearchCriteria tous = new CautionCommissionConfigSearchCriteria(null, null);
        connecter("DEPT_MARCHES:MEMBER");
        assertThat(commissions.findAll(tous, PageRequest.of(0, 20)).getStatusCode().is2xxSuccessful()).isTrue();
        connecter("DEPT_Finance:MEMBER");
        assertThat(commissions.findAll(tous, PageRequest.of(0, 20)).getStatusCode().is2xxSuccessful()).isTrue();
        assertThatThrownBy(() -> commissions.delete(1L)).isInstanceOf(AccessDeniedException.class);
        connecter("DEPT_TRESORERIE:MEMBER");
        assertThatThrownBy(() -> commissions.findAll(tous, PageRequest.of(0, 20))).isInstanceOf(AccessDeniedException.class);
    }
}
