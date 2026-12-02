package staport.finance.gBanque.creditspot;

import jakarta.validation.Validation;
import org.junit.jupiter.api.AfterEach;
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
import staport.finance.gBanque.creditspot.controller.CreditSpotController;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GBAN-65 : la ligne de crédit spot (créer, consulter, modifier, archiver, supprimer, exports, droits). */
class CreditSpotIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String FINANCE = "DEPT_Finance:MEMBER";

    @Autowired private CreditSpotController controller;
    @Autowired private JdbcTemplate jdbc;

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "testeur", null, Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    private long banque() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'CS" + n + "', 'Agence', 'BANQUE SPOT " + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private static CreditSpotRequestDto demande(long banqueId) {
        return new CreditSpotRequestDto(banqueId, new BigDecimal("2000000.00"), new BigDecimal("5.5000"),
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 3, 1));
    }

    private CreditSpotResponseDto creerCredit(long banqueId) {
        return controller.creer(demande(banqueId)).getBody();
    }

    @Test
    @DisplayName("Finance crée un crédit spot : il est ACTIF, se relit et reprend les valeurs saisies")
    void creation_et_lecture() {
        connecter(FINANCE);
        long banqueId = banque();

        CreditSpotResponseDto cree = creerCredit(banqueId);

        assertThat(cree.statut()).isEqualTo(StatutCreditSpot.ACTIF);
        CreditSpotResponseDto relu = controller.getById(cree.id()).getBody();
        assertThat(relu.banqueId()).isEqualTo(banqueId);
        assertThat(relu.plafond()).isEqualByComparingTo("2000000.00");
        assertThat(relu.tauxAnnuel()).isEqualByComparingTo("5.5");
        assertThat(relu.dateDebut()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(relu.dateFin()).isEqualTo(LocalDate.of(2027, 3, 1));
    }

    @Test
    @DisplayName("Plusieurs crédits actifs peuvent coexister chez la même banque")
    void plusieursCreditsActifsParBanque() {
        connecter(FINANCE);
        long banqueId = banque();

        creerCredit(banqueId);
        creerCredit(banqueId);

        var page = controller.rechercher(new CreditSpotSearchDto(banqueId, StatutCreditSpot.ACTIF), PageRequest.of(0, 10), null, false).getBody();
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Les champs obligatoires et leurs bornes sont validés (plafond > 0, taux entre 0 et 100)")
    void validationDesChamps() {
        var validateur = Validation.buildDefaultValidatorFactory().getValidator();
        var invalide = new CreditSpotRequestDto(null, BigDecimal.ZERO, new BigDecimal("101"), null, null);

        var messages = validateur.validate(invalide).stream().map(v -> v.getMessage()).toList();

        assertThat(messages).contains("La banque est obligatoire", "Le plafond doit être supérieur à zéro",
                "Le taux annuel ne peut pas dépasser 100 %", "La date de début est obligatoire", "La date de fin est obligatoire");
        assertThat(validateur.validate(demande(1L))).isEmpty();
    }

    @Test
    @DisplayName("La date de fin ne peut pas précéder la date de début")
    void dateFinAvantDebut() {
        connecter(FINANCE);
        var dto = new CreditSpotRequestDto(banque(), new BigDecimal("1000"), BigDecimal.ONE,
                LocalDate.of(2027, 3, 1), LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> controller.creer(dto)).isInstanceOf(ValidationException.class)
                .hasMessageContaining("date de fin");
    }

    @Test
    @DisplayName("Une banque inconnue est refusée (introuvable)")
    void banqueInconnue() {
        connecter(FINANCE);

        assertThatThrownBy(() -> controller.creer(demande(987654321L))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Un crédit actif se modifie ; Finance peut l'archiver, et un crédit archivé n'est plus modifiable ni archivable")
    void modification_et_archivage() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = creerCredit(banqueId);

        var nouveau = new CreditSpotRequestDto(banqueId, new BigDecimal("3000000.00"), new BigDecimal("6.0"),
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 1));
        assertThat(controller.modifier(credit.id(), nouveau).getBody().plafond()).isEqualByComparingTo("3000000.00");

        assertThat(controller.archiver(credit.id()).getBody().statut()).isEqualTo(StatutCreditSpot.ARCHIVE);
        assertThatThrownBy(() -> controller.modifier(credit.id(), nouveau)).isInstanceOf(ValidationException.class)
                .hasMessageContaining("archivé");
        assertThatThrownBy(() -> controller.archiver(credit.id())).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("La liste de choix (statut ACTIF) n'affiche pas les crédits archivés ; sans filtre elle les affiche")
    void listeDeChoixSansArchives() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto actif = creerCredit(banqueId);
        CreditSpotResponseDto archive = creerCredit(banqueId);
        controller.archiver(archive.id());

        var actifs = controller.rechercher(new CreditSpotSearchDto(banqueId, StatutCreditSpot.ACTIF), PageRequest.of(0, 10), null, false).getBody();
        var tous = controller.rechercher(new CreditSpotSearchDto(banqueId, null), PageRequest.of(0, 10), null, false).getBody();

        assertThat(actifs.getContent()).extracting(CreditSpotResponseDto::id).containsExactly(actif.id());
        assertThat(tous.getContent()).extracting(CreditSpotResponseDto::id).containsExactlyInAnyOrder(actif.id(), archive.id());
    }

    @Test
    @DisplayName("La recherche est paginée côté serveur")
    void recherchePaginee() {
        connecter(FINANCE);
        long banqueId = banque();
        for (int i = 0; i < 3; i++) {
            creerCredit(banqueId);
        }

        var page = controller.rechercher(new CreditSpotSearchDto(banqueId, null), PageRequest.of(0, 2), null, false).getBody();

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("La suppression est réservée à l'administrateur système : refusée à Finance, permise à l'administrateur")
    void suppression_reserveeAdministrateur() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = creerCredit(banque());

        assertThatThrownBy(() -> controller.supprimer(credit.id())).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.clearContext();
        connecter("SYSTEM_ADMIN");
        assertThat(controller.supprimer(credit.id()).getStatusCode().value()).isEqualTo(204);
        assertThatThrownBy(() -> controller.getById(credit.id())).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Un autre département ne peut ni consulter, ni créer, ni archiver, ni exporter")
    void autreDepartementRefuse() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = creerCredit(banque());
        SecurityContextHolder.clearContext();
        connecter("DEPT_MARCHES:MEMBER");

        assertThatThrownBy(() -> controller.getById(credit.id())).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.creer(demande(1L))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.archiver(credit.id())).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.exporterPdf(new CreditSpotSearchDto(null, null), null, false, null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Les exports PDF et Excel se génèrent avec les crédits filtrés")
    void exports() {
        connecter(FINANCE);
        long banqueId = banque();
        creerCredit(banqueId);
        var criteres = new CreditSpotSearchDto(banqueId, null);

        byte[] pdf = controller.exporterPdf(criteres, null, false, null).getBody();
        byte[] excel = controller.exporterExcel(criteres, null, false, null).getBody();

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        assertThat(new String(excel, 0, 2)).isEqualTo("PK");
        assertThat(excel.length).isGreaterThan(1000);
    }
}
