package staport.finance.gBanque.creditspot;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.service.AgiosService;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.creditspot.controller.CreditSpotController;
import staport.finance.gBanque.creditspot.controller.DeblocageCreditSpotController;
import staport.finance.gBanque.creditspot.controller.RemboursementCreditSpotController;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.dtos.TransactionUpdateRequestDto;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.ITransactionService;
import staport.finance.gBanque.validation.controler.ValidationController;
import staport.finance.gBanque.validation.dtos.lot.BatchValidationRequestDto;
import staport.finance.gBanque.validation.services.BatchValidationService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-70 : les agios des remboursements de crédit spot — création à la validation du remboursement, calcul « premier
 * débloqué, premier remboursé » en dates de valeur, recalcul des agios non rapprochés (transaction modifiée, taux du crédit
 * modifié), agios rapprochés figés, suppression à l'annulation du remboursement, refus d'une chronologie impossible, fiche de
 * calcul, agios lu dans la liste des remboursements.
 */
class AgiosCreditSpotIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String FINANCE = "DEPT_Finance:MEMBER";
    private static final String ADMIN = "SYSTEM_ADMIN";
    private static final LocalDate DEBUT = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2027, 3, 1);

    @Autowired private CreditSpotController creditController;
    @Autowired private DeblocageCreditSpotController deblocageController;
    @Autowired private RemboursementCreditSpotController remboursementController;
    @Autowired private BatchValidationService batchValidation;
    @Autowired private ValidationController validationController;
    @Autowired private ITransactionService transactionService;
    @Autowired private IAgiosValidationService agiosValidation;
    @Autowired private AgiosService agiosService;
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
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'AG" + n + "', 'Agence', 'BANQUE AGIOS SPOT " + n + "', 'Adresse', "
                + "'MAD', decode('00', 'hex')) RETURNING id", Long.class);
    }

    private CreditSpotResponseDto credit(long banqueId, String taux) {
        return creditController.creer(new CreditSpotRequestDto(banqueId, new BigDecimal("1000000.00"), new BigDecimal(taux), DEBUT, FIN))
                .getBody();
    }

    private DeblocageCreditSpotResponseDto deblocage(long creditId, String montant) {
        return deblocageController.creer(new DeblocageCreditSpotRequestDto(creditId, "Tirage", "Tirage chantier",
                new BigDecimal(montant), LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10))).getBody();
    }

    /** Remboursements du crédit, du plus ancien au plus récent (les automatiques naissent avec les déblocages). */
    private List<Long> remboursements(long creditId) {
        return jdbc.queryForList("SELECT id FROM remboursement_credit_spot WHERE credit_spot_id = ? ORDER BY id", Long.class, creditId);
    }

    /** Fixe le montant du remboursement, émis le 09/01 : sa date de valeur ne précède jamais son émission (GBAN-84). */
    private void montant(long creditId, long remboursementId, String montant) {
        remboursementController.modifier(remboursementId, new RemboursementCreditSpotRequestDto(creditId, "Retour", "Retour banque",
                new BigDecimal(montant), LocalDate.of(2027, 1, 9)));
    }

    private long rapprochement(long banqueId) {
        return jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (" + banqueId + ", '2027-01-31', 'EN_COURS', now(), now()) RETURNING id", Long.class);
    }

    private long valider(TransactionSource source, long id, long banqueId, long rapprochementId, LocalDate dateValeur) {
        var requete = new BatchValidationRequestDto(source, null, banqueId, List.of(id), dateValeur, dateValeur, 0.0, null,
                "Obs validation", "Libellé validation", rapprochementId, null, null, null);
        return batchValidation.processBatch(requete).operationsValidees().get(0).idTransaction();
    }

    private Map<String, Object> agios(long remboursementId) {
        return jdbc.queryForMap("SELECT id, type_agios, periodicite, status, taux_annuel, montant_calcule_ht, montant_calcule, "
                + "montant_facture, date_emission, banque_id, libelle, observation FROM agios WHERE remboursement_credit_spot_id = ?",
                remboursementId);
    }

    private int nombreAgios(long remboursementId) {
        return jdbc.queryForObject("SELECT count(*) FROM agios WHERE remboursement_credit_spot_id = ?", Integer.class, remboursementId);
    }

    private static BigDecimal dec(Object valeur) {
        return (BigDecimal) valeur;
    }

    /** Crédit à 6 % : D1 100 000 (valeur 10/12), D2 50 000 (valeur 20/12), R1 120 000 (valeur 09/01), R2 30 000 (valeur 19/01). */
    private record Scenario(long banqueId, long creditId, long rapprochementId, long d1, long d2, long r1, long r2,
                            long transactionD1, long transactionR1, long transactionR2) { }

    private Scenario scenario() {
        long banqueId = banque();
        long creditId = credit(banqueId, "6").id();
        long d1 = deblocage(creditId, "100000.00").id();
        long d2 = deblocage(creditId, "50000.00").id();
        List<Long> auto = remboursements(creditId);
        long r1 = auto.get(0);
        long r2 = auto.get(1);
        montant(creditId, r2, "30000.00");
        montant(creditId, r1, "120000.00");
        long rapprochement = rapprochement(banqueId);
        long tD1 = valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d1, banqueId, rapprochement, LocalDate.of(2026, 12, 10));
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d2, banqueId, rapprochement, LocalDate.of(2026, 12, 20));
        long tR1 = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r1, banqueId, rapprochement, LocalDate.of(2027, 1, 9));
        long tR2 = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r2, banqueId, rapprochement, LocalDate.of(2027, 1, 19));
        return new Scenario(banqueId, creditId, rapprochement, d1, d2, r1, r2, tD1, tR1, tR2);
    }

    private void rapprocherAgios(long agiosId, long rapprochementId, String facture) {
        agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, 10d, null, null, LocalDate.of(2027, 1, 25),
                LocalDate.of(2027, 1, 25), "Obs agios", "Agios crédit spot", rapprochementId, new BigDecimal(facture), null));
    }

    @Test
    @DisplayName("Validation : un agios prévu par remboursement payé, calcul FIFO en dates de valeur, TTC à 10 % de TVA")
    void creationALaValidation() {
        connecter(FINANCE);
        Scenario s = scenario();

        var a1 = agios(s.r1());
        assertThat(a1.get("type_agios")).isEqualTo("CREDIT_SPOT");
        assertThat(a1.get("periodicite")).isEqualTo("PAR_REMBOURSEMENT");
        assertThat(a1.get("status")).isEqualTo("PREVU");
        assertThat(((Number) a1.get("banque_id")).longValue()).isEqualTo(s.banqueId());
        assertThat(a1.get("date_emission").toString()).isEqualTo("2027-01-09");
        assertThat(dec(a1.get("taux_annuel"))).isEqualByComparingTo("6");
        // (100 000 × 30 j + 20 000 × 20 j) × 6 % / 360 = 566,67 HT ; + 10 % de TVA = 623,34 TTC
        assertThat(dec(a1.get("montant_calcule_ht"))).isEqualByComparingTo("566.67");
        assertThat(dec(a1.get("montant_calcule"))).isEqualByComparingTo("623.34");
        assertThat(a1.get("montant_facture")).isNull();
        assertThat((String) a1.get("libelle")).startsWith("Agios crédit spot BANQUE AGIOS SPOT").contains("remboursement du 09/01/2027");
        assertThat((String) a1.get("observation")).contains("100 000,00 DH du déblocage du 10/12/2026 sur 30 jours")
                .contains("20 000,00 DH du déblocage du 20/12/2026 sur 20 jours");
        // R2 consomme le reste de D2 : 30 000 × 30 j × 6 % / 360 = 150,00 HT
        assertThat(dec(agios(s.r2()).get("montant_calcule_ht"))).isEqualByComparingTo("150.00");

        // La liste des remboursements lit l'agios (jamais recopié) ; un remboursement prévu n'en a pas.
        var page = remboursementController.rechercher(new RemboursementCreditSpotSearchDto(s.banqueId(), null, null, null, null, null,
                null, null, null, null, null, null, null), PageRequest.of(0, 10)).getBody().getContent();
        RemboursementCreditSpotResponseDto r1 = page.stream().filter(r -> r.id() == s.r1()).findFirst().orElseThrow();
        assertThat(r1.agiosTtc()).isEqualByComparingTo("623.34");
        assertThat(r1.agiosRapproche()).isFalse();
        assertThat(remboursementController.getById(s.r2()).getBody().agiosId()).isEqualTo(((Number) agios(s.r2()).get("id")).longValue());
    }

    @Test
    @DisplayName("GBAN-87 : l'agios prévisionnel naît avec le remboursement prévu, suit ses changements, ne se rapproche pas, disparaît avec lui")
    void previsionnel() {
        connecter(FINANCE);
        long banqueId = banque();
        long creditId = credit(banqueId, "6").id();
        // Déblocage de 200 000 émis le 10/12, échéance le 10/01 : son remboursement automatique porte l'agios prévisionnel.
        long d = deblocage(creditId, "200000.00").id();
        long r = remboursements(creditId).get(0);

        var a = agios(r);
        assertThat(a.get("type_agios")).isEqualTo("CREDIT_SPOT");
        assertThat(a.get("status")).isEqualTo("PREVU");
        assertThat(a.get("date_emission").toString()).isEqualTo("2027-01-10");
        assertThat((String) a.get("libelle")).contains("remboursement du 10/01/2027");
        // 200 000 × 31 j × 6 % / 360 = 1 033,33 HT ; + 10 % = 1 136,66 TTC
        assertThat(dec(a.get("montant_calcule_ht"))).isEqualByComparingTo("1033.33");
        assertThat(dec(a.get("montant_calcule"))).isEqualByComparingTo("1136.66");
        assertThat(remboursementController.getById(r).getBody().agiosTtc()).isEqualByComparingTo("1136.66");
        long agiosId = ((Number) a.get("id")).longValue();
        assertThat(agiosService.getFicheCalcul(agiosId).origine()).startsWith("Remboursement prévu du 10/01/2027");

        // Pas de rapprochement tant que le remboursement est prévu.
        long rapprochement = rapprochement(banqueId);
        assertThatThrownBy(() -> rapprocherAgios(agiosId, rapprochement, "1136.66"))
                .isInstanceOf(ValidationException.class).hasMessageContaining("prévisionnel").hasMessageContaining("Payez d'abord le remboursement");

        // Remboursement avancé au 31/12 : 21 jours, 700,00 HT.
        remboursementController.modifier(r, new RemboursementCreditSpotRequestDto(creditId, "Retour", "Retour banque",
                new BigDecimal("200000.00"), LocalDate.of(2026, 12, 31)));
        assertThat(dec(agios(r).get("montant_calcule_ht"))).isEqualByComparingTo("700.00");
        assertThat(agios(r).get("date_emission").toString()).isEqualTo("2026-12-31");
        // Déblocage payé, valeur au 12/12 : les jours partent de sa date de valeur, 19 jours, 633,33 HT.
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d, banqueId, rapprochement, LocalDate.of(2026, 12, 12));
        assertThat(dec(agios(r).get("montant_calcule_ht"))).isEqualByComparingTo("633.33");
        assertThat(((Number) agios(r).get("id")).longValue()).as("le même agios, recalculé").isEqualTo(agiosId);

        connecter(ADMIN);
        remboursementController.supprimer(r);
        assertThat(nombreAgios(r)).isZero();
    }

    @Test
    @DisplayName("Fiche de calcul : les parts de déblocages remboursées, la période de la plus ancienne, les montants enregistrés")
    void ficheDeCalcul() {
        connecter(FINANCE);
        Scenario s = scenario();

        var fiche = agiosService.getFicheCalcul(((Number) agios(s.r1()).get("id")).longValue());

        assertThat(fiche.periodicite()).isEqualTo("PAR_REMBOURSEMENT");
        assertThat(fiche.origine()).startsWith("Remboursement du 09/01/2027 – crédit spot n° " + s.creditId());
        assertThat(fiche.base()).isEqualByComparingTo("120000.00");
        assertThat(fiche.debut()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(fiche.fin()).isEqualTo(LocalDate.of(2027, 1, 9));
        assertThat(fiche.jours()).isEqualTo(30);
        assertThat(fiche.parts()).hasSize(2);
        assertThat(fiche.parts().get(1).montant()).isEqualByComparingTo("20000.00");
        assertThat(fiche.parts().get(1).jours()).isEqualTo(20);
        assertThat(fiche.totalTtc()).isEqualByComparingTo("623.34");
    }

    @Test
    @DisplayName("Taux du crédit modifié : les agios non rapprochés suivent, l'agios rapproché reste figé")
    void tauxModifie() {
        connecter(FINANCE);
        Scenario s = scenario();
        long agiosR1 = ((Number) agios(s.r1()).get("id")).longValue();
        rapprocherAgios(agiosR1, s.rapprochementId(), "625.00");

        creditController.modifier(s.creditId(), new CreditSpotRequestDto(s.banqueId(), new BigDecimal("1000000.00"),
                new BigDecimal("7.2"), DEBUT, FIN));

        var a1 = agios(s.r1());
        assertThat(dec(a1.get("taux_annuel"))).isEqualByComparingTo("6");
        assertThat(dec(a1.get("montant_calcule_ht"))).isEqualByComparingTo("566.67");
        assertThat(dec(a1.get("montant_facture"))).isEqualByComparingTo("625.00");
        var a2 = agios(s.r2());
        assertThat(dec(a2.get("taux_annuel"))).isEqualByComparingTo("7.2");
        // 30 000 × 30 j × 7,2 % / 360 = 180,00 HT
        assertThat(dec(a2.get("montant_calcule_ht"))).isEqualByComparingTo("180.00");
        assertThat(dec(a2.get("montant_calcule"))).isEqualByComparingTo("198.00");
        assertThat(remboursementController.getById(s.r1()).getBody().agiosTtc()).as("rapproché : le facturé").isEqualByComparingTo("625.00");
    }

    @Test
    @DisplayName("Transaction du remboursement modifiée (date de valeur, montant) : son agios et les suivants sont recalculés")
    void transactionModifiee() {
        connecter(FINANCE);
        Scenario s = scenario();

        // R1 payé le 19/01 au lieu du 09/01 : 100 000 × 40 + 20 000 × 30 = 4 600 000 × 6 / 36 000 = 766,67
        transactionService.updateTransactionById(s.transactionR1(), new TransactionUpdateRequestDto(LocalDate.of(2027, 1, 19),
                LocalDate.of(2027, 1, 19), "Libellé", "Obs", 0.0, null, null, null, null, null));
        assertThat(dec(agios(s.r1()).get("montant_calcule_ht"))).isEqualByComparingTo("766.67");

        // R1 ramené à 100 000 : il ne consomme plus que D1 ; R2 prend toujours 30 000 sur D2.
        transactionService.updateTransactionById(s.transactionR1(), new TransactionUpdateRequestDto(LocalDate.of(2027, 1, 19),
                LocalDate.of(2027, 1, 19), "Libellé", "Obs", 0.0, null, null, new BigDecimal("100000.00"), null, null));
        // 100 000 × 40 × 6 / 36 000 = 666,67
        assertThat(dec(agios(s.r1()).get("montant_calcule_ht"))).isEqualByComparingTo("666.67");
        assertThat(dec(agios(s.r2()).get("montant_calcule_ht"))).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Annulation du remboursement : son agios non rapproché redevient prévisionnel ; rapproché, l'annulation est refusée")
    void annulationDuRemboursement() {
        connecter(FINANCE);
        Scenario s = scenario();
        long agiosR1 = ((Number) agios(s.r1()).get("id")).longValue();
        rapprocherAgios(agiosR1, s.rapprochementId(), "625.00");

        assertThatThrownBy(() -> validationController.annulerTransaction(s.transactionR1()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Annulez d'abord la transaction de l'agios " + agiosR1);
        assertThat(remboursementController.getById(s.r1()).getBody().statut().name()).isEqualTo("PAYE");

        validationController.annulerTransaction(s.transactionR2());
        // Redevenu prévu, R2 garde un agios prévisionnel, jusqu'à son émission du 09/01 : 30 000 × 20 j × 6 % / 360 = 100,00 HT.
        assertThat(nombreAgios(s.r2())).isEqualTo(1);
        assertThat(agios(s.r2()).get("status")).isEqualTo("PREVU");
        assertThat(agios(s.r2()).get("date_emission").toString()).isEqualTo("2027-01-09");
        assertThat(dec(agios(s.r2()).get("montant_calcule_ht"))).isEqualByComparingTo("100.00");
        // Revalidé, le remboursement retrouve un agios neuf.
        valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, s.r2(), s.banqueId(), s.rapprochementId(), LocalDate.of(2027, 1, 19));
        assertThat(dec(agios(s.r2()).get("montant_calcule_ht"))).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Chronologie impossible : remboursement payé avant le déblocage qui le couvre, refusé (validation et modification)")
    void chronologieImpossible() {
        connecter(FINANCE);
        long banqueId = banque();
        long creditId = credit(banqueId, "6").id();
        long d = deblocage(creditId, "100000.00").id();
        long r = remboursements(creditId).get(0);
        long rapprochement = rapprochement(banqueId);
        long tD = valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d, banqueId, rapprochement, LocalDate.of(2027, 1, 15));

        assertThatThrownBy(() -> valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r, banqueId, rapprochement, LocalDate.of(2027, 1, 10)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Chronologie impossible");
        assertThat(remboursementController.getById(r).getBody().statut().name()).isEqualTo("PREVU");
        // Prévu, émis le 10/01 avant la valeur tardive du déblocage (15/01) : agios prévisionnel nul, sans refus (GBAN-87).
        assertThat(dec(agios(r).get("montant_calcule_ht"))).isEqualByComparingTo("0.00");

        valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r, banqueId, rapprochement, LocalDate.of(2027, 1, 20));
        // Décaler la valeur du déblocage après le remboursement est refusé, la date reste inchangée.
        assertThatThrownBy(() -> transactionService.updateTransactionById(tD, new TransactionUpdateRequestDto(LocalDate.of(2027, 1, 25),
                LocalDate.of(2027, 1, 25), "Libellé", "Obs", 0.0, null, null, null, null, null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Chronologie impossible");
        assertThat(deblocageController.getById(d).getBody().dateValeur()).isEqualTo(LocalDate.of(2027, 1, 15));
    }

    @Test
    @DisplayName("Un agios de crédit spot ne se modifie ni ne se supprime depuis la liste des agios")
    void agiosIndividuel() {
        connecter(FINANCE);
        Scenario s = scenario();
        long agiosId = ((Number) agios(s.r2()).get("id")).longValue();

        assertThatThrownBy(() -> agiosService.deleteAgios(agiosId))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("remboursement de crédit spot");
        assertThat(agiosService.getById(agiosId).individuel()).isTrue();
        assertThat(agiosService.getById(agiosId).remboursementCreditSpotId()).isEqualTo(s.r2());
    }
}
