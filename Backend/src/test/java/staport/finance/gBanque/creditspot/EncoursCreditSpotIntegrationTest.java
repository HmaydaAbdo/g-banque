package staport.finance.gBanque.creditspot;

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
import staport.finance.gBanque.creditspot.controller.CreditSpotBatchController;
import staport.finance.gBanque.creditspot.controller.CreditSpotController;
import staport.finance.gBanque.creditspot.controller.DeblocageCreditSpotController;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotEncoursResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.MouvementEncoursCreditSpotDto;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.dtos.lot.BatchValidationRequestDto;
import staport.finance.gBanque.validation.services.BatchValidationService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-71 : encours et disponible d'un crédit spot (vue prévisionnelle ou payé uniquement, date de consultation), détail des
 * mouvements comptés, exports et surveillance de l'expiration.
 */
class EncoursCreditSpotIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String FINANCE = "DEPT_Finance:MEMBER";
    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 31);

    @Autowired private CreditSpotController creditController;
    @Autowired private DeblocageCreditSpotController deblocageController;
    @Autowired private CreditSpotBatchController batchController;
    @Autowired private BatchValidationService batchValidation;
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
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'EC" + n + "', 'Agence', 'BANQUE ENCOURS " + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private CreditSpotResponseDto credit(long banqueId, LocalDate debut, LocalDate fin) {
        return creditController.creer(new CreditSpotRequestDto(banqueId, new BigDecimal("1000000.00"), new BigDecimal("6"), debut, fin))
                .getBody();
    }

    private DeblocageCreditSpotResponseDto deblocage(long creditId, String montant, LocalDate emission, LocalDate echeance) {
        return deblocageController.creer(new DeblocageCreditSpotRequestDto(creditId, "Tirage " + montant, "Obs",
                new BigDecimal(montant), emission, echeance)).getBody();
    }

    private void valider(DeblocageCreditSpotResponseDto d, long banqueId, LocalDate dateValeur) {
        long rapprochement = jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, "
                + "updated_at) VALUES (" + banqueId + ", '2026-03-31', 'EN_COURS', now(), now()) RETURNING id", Long.class);
        batchValidation.processBatch(new BatchValidationRequestDto(TransactionSource.CREDIT_SPOT_DEBLOCAGE, null, banqueId,
                List.of(d.id()), dateValeur, dateValeur, 0.0, null, "Obs", "Libellé", rapprochement, null, null, null));
    }

    private CreditSpotResponseDto lu(long banqueId, LocalDate date, boolean payeSeulement) {
        return creditController.rechercher(new CreditSpotSearchDto(banqueId, null), PageRequest.of(0, 10), date, payeSeulement)
                .getBody().getContent().get(0);
    }

    /**
     * Crédit d'un million : déblocage de 300 000 émis le 01/03 et payé en valeur du 05/03 (remboursement automatique prévu le
     * 01/06), déblocage de 200 000 prévu le 01/04 (remboursement automatique prévu le 01/12/2026, après aujourd'hui).
     */
    private record Jeu(long banqueId, long creditId, long d1, long d2) {}

    private Jeu jeu() {
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, DEBUT, FIN);
        DeblocageCreditSpotResponseDto d1 = deblocage(credit.id(), "300000.00", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 6, 1));
        DeblocageCreditSpotResponseDto d2 = deblocage(credit.id(), "200000.00", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 12, 1));
        valider(d1, banqueId, LocalDate.of(2026, 3, 5));
        return new Jeu(banqueId, credit.id(), d1.id(), d2.id());
    }

    @Test
    @DisplayName("Un payé compte dès sa date de valeur, un prévu dès son émission ; « payé uniquement » ignore les prévus")
    void encoursALaDate() {
        connecter(FINANCE);
        Jeu j = jeu();

        // Le 03/03 : le déblocage payé ne compte qu'à sa valeur (05/03), le prévu qu'au 01/04.
        assertThat(lu(j.banqueId(), LocalDate.of(2026, 3, 3), false).encours()).isEqualByComparingTo("0");
        assertThat(lu(j.banqueId(), LocalDate.of(2026, 3, 5), false).encours()).isEqualByComparingTo("300000.00");

        CreditSpotResponseDto avril = lu(j.banqueId(), LocalDate.of(2026, 4, 15), false);
        assertThat(avril.encours()).isEqualByComparingTo("500000.00");
        assertThat(avril.disponible()).isEqualByComparingTo("500000.00");
        assertThat(lu(j.banqueId(), LocalDate.of(2026, 4, 15), true).encours()).isEqualByComparingTo("300000.00");

        // Aujourd'hui (date absente) : le remboursement prévu du 01/06 est déduit, celui du 01/12 pas encore.
        CreditSpotResponseDto jour = lu(j.banqueId(), null, false);
        assertThat(jour.encours()).isEqualByComparingTo("200000.00");
        assertThat(jour.disponible()).isEqualByComparingTo("800000.00");
        assertThat(lu(j.banqueId(), null, true).encours()).isEqualByComparingTo("300000.00");

        // La fiche du crédit (getById) : aujourd'hui, vue prévisionnelle.
        assertThat(creditController.getById(j.creditId()).getBody().encours()).isEqualByComparingTo("200000.00");
    }

    @Test
    @DisplayName("Le détail liste les mouvements comptés à la date, dans l'ordre de leur prise en compte ; leur solde est l'encours")
    void detailDesMouvements() {
        connecter(FINANCE);
        Jeu j = jeu();

        CreditSpotEncoursResponseDto avril = creditController.encours(j.creditId(), LocalDate.of(2026, 4, 15), false).getBody();
        assertThat(avril.dateReference()).isEqualTo(LocalDate.of(2026, 4, 15));
        assertThat(avril.mouvements()).extracting(MouvementEncoursCreditSpotDto::id).containsExactly(j.d1(), j.d2());
        assertThat(avril.mouvements().get(0).dateComptee()).isEqualTo(LocalDate.of(2026, 3, 5));
        assertThat(avril.mouvements().get(0).statut()).isEqualTo("PAYE");
        assertThat(avril.mouvements().get(1).dateComptee()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(avril.credit().encours()).isEqualByComparingTo("500000.00");

        CreditSpotEncoursResponseDto jour = creditController.encours(j.creditId(), null, false).getBody();
        assertThat(jour.mouvements()).extracting(MouvementEncoursCreditSpotDto::nature)
                .containsExactly("DEBLOCAGE", "DEBLOCAGE", "REMBOURSEMENT");
        BigDecimal solde = jour.mouvements().stream()
                .map(m -> "DEBLOCAGE".equals(m.nature()) ? m.montant() : m.montant().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(solde).isEqualByComparingTo(jour.credit().encours());

        assertThat(creditController.encours(j.creditId(), LocalDate.of(2026, 4, 15), true).getBody().mouvements())
                .extracting(MouvementEncoursCreditSpotDto::id).containsExactly(j.d1());
    }

    @Test
    @DisplayName("Une date de consultation future est refusée ; un autre département n'accède pas au détail")
    void dateFutureEtDroits() {
        connecter(FINANCE);
        Jeu j = jeu();
        LocalDate demain = LocalDate.now().plusDays(1);

        assertThatThrownBy(() -> creditController.encours(j.creditId(), demain, false))
                .isInstanceOf(ValidationException.class).hasMessageContaining("postérieure à aujourd'hui");
        assertThatThrownBy(() -> creditController.rechercher(new CreditSpotSearchDto(j.banqueId(), null), PageRequest.of(0, 10), demain, false))
                .isInstanceOf(ValidationException.class);

        SecurityContextHolder.clearContext();
        connecter("DEPT_MARCHES:MEMBER");
        assertThatThrownBy(() -> creditController.encours(j.creditId(), null, false)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> batchController.lancer()).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Les exports suivent la date et la vue « payé uniquement »")
    void exports() {
        connecter(FINANCE);
        Jeu j = jeu();
        var criteres = new CreditSpotSearchDto(j.banqueId(), null);

        byte[] pdf = creditController.exporterPdf(criteres, LocalDate.of(2026, 4, 15), true).getBody();
        byte[] excel = creditController.exporterExcel(criteres, LocalDate.of(2026, 4, 15), true).getBody();

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        assertThat(new String(excel, 0, 2)).isEqualTo("PK");
    }

    @Test
    @DisplayName("Surveillance de l'expiration : tout crédit actif expiré ou proche de sa fin est notifié ; archivé ou lointain, non")
    void surveillanceDeLExpiration() {
        connecter(FINANCE);
        long banqueId = banque();
        LocalDate aujourdhui = LocalDate.now();
        CreditSpotResponseDto expire = credit(banqueId, aujourdhui.minusMonths(6), aujourdhui.minusDays(1));
        CreditSpotResponseDto imminent = credit(banqueId, aujourdhui.minusMonths(1), aujourdhui.plusDays(20));
        CreditSpotResponseDto prochain = credit(banqueId, aujourdhui.minusMonths(1), aujourdhui.plusMonths(2).plusDays(5));
        CreditSpotResponseDto lointain = credit(banqueId, aujourdhui, aujourdhui.plusMonths(8));
        CreditSpotResponseDto archive = credit(banqueId, aujourdhui.minusMonths(6), aujourdhui.minusDays(1));
        creditController.archiver(archive.id());

        connecter("SYSTEM_ADMIN");
        batchController.lancer();

        assertThat(notification(expire.id())).isEqualTo("ALERT:Crédit spot expiré");
        assertThat(notification(imminent.id())).isEqualTo("ALERT:Crédit spot - Expiration imminente");
        assertThat(notification(prochain.id())).isEqualTo("WARNING:Crédit spot - Expiration prochaine");
        assertThat(notification(lointain.id())).isNull();
        assertThat(notification(archive.id())).isNull();
    }

    /** Type et titre de la dernière notification qui cite ce crédit, ou null. */
    private String notification(long creditId) {
        return jdbc.query("SELECT type || ':' || title FROM notifications WHERE content LIKE ? ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? rs.getString(1) : null, "%crédit spot " + creditId + " (%");
    }
}
