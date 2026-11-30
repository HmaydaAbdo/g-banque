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
import staport.finance.gBanque.creditspot.controller.DeblocageCreditSpotController;
import staport.finance.gBanque.creditspot.controller.RemboursementCreditSpotController;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.dtos.TransactionUpdateRequestDto;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.ITransactionService;
import staport.finance.gBanque.validation.dtos.lot.BatchValidationRequestDto;
import staport.finance.gBanque.validation.controler.ValidationController;
import staport.finance.gBanque.validation.services.BatchValidationService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-68 : les remboursements de crédit spot — remboursement automatique à la création d'un déblocage, saisie, règle
 * « remboursements ≤ déblocages » (saisie et paiement), validation en décaissement, modification depuis la transaction,
 * retour à « prévu », suppression, droits, vue du récapitulatif, plafond B. GBAN-69 : garde de la modification du crédit.
 */
class RemboursementCreditSpotIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String FINANCE = "DEPT_Finance:MEMBER";
    private static final String ADMIN = "SYSTEM_ADMIN";
    private static final LocalDate DEBUT = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2027, 3, 1);

    @Autowired private CreditSpotController creditController;
    @Autowired private DeblocageCreditSpotController deblocageController;
    @Autowired private RemboursementCreditSpotController controller;
    @Autowired private BatchValidationService batchValidation;
    @Autowired private ValidationController validationController;
    @Autowired private ITransactionService transactionService;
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
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'RB" + n + "', 'Agence', 'BANQUE REMB " + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private CreditSpotResponseDto credit(long banqueId, String plafond) {
        return creditController.creer(new CreditSpotRequestDto(banqueId, new BigDecimal(plafond), new BigDecimal("5.5"), DEBUT, FIN)).getBody();
    }

    private DeblocageCreditSpotResponseDto deblocage(long creditId, String montant) {
        return deblocage(creditId, montant, LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10));
    }

    private DeblocageCreditSpotResponseDto deblocage(long creditId, String montant, LocalDate emission, LocalDate echeance) {
        return deblocageController.creer(new DeblocageCreditSpotRequestDto(creditId, "Tirage chantier", "Premier tirage",
                new BigDecimal(montant), emission, echeance)).getBody();
    }

    private static RemboursementCreditSpotRequestDto demande(long creditId, String montant) {
        return demandeLe(creditId, montant, LocalDate.of(2027, 1, 20));
    }

    private static RemboursementCreditSpotRequestDto demandeLe(long creditId, String montant, LocalDate emission) {
        return new RemboursementCreditSpotRequestDto(creditId, "Retour banque", "Remboursement partiel", new BigDecimal(montant),
                emission);
    }

    private RemboursementCreditSpotResponseDto remboursement(long creditId, String montant) {
        return controller.creer(demande(creditId, montant)).getBody();
    }

    /** Le remboursement créé automatiquement avec le déblocage (le seul du crédit à ce moment). */
    private RemboursementCreditSpotResponseDto remboursementAuto(long creditId) {
        Long id = jdbc.queryForObject("SELECT id FROM remboursement_credit_spot WHERE credit_spot_id = ? ORDER BY id LIMIT 1",
                Long.class, creditId);
        return controller.getById(id).getBody();
    }

    private long rapprochement(long banqueId) {
        return jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (" + banqueId + ", '2027-01-31', 'EN_COURS', now(), now()) RETURNING id", Long.class);
    }

    private long valider(TransactionSource source, long id, long banqueId, long rapprochementId) {
        var requete = new BatchValidationRequestDto(source, null, banqueId, List.of(id), LocalDate.of(2027, 1, 22),
                LocalDate.of(2027, 1, 21), 0.0, null, "Obs validation", "Libellé validation", rapprochementId, null, null, null);
        return batchValidation.processBatch(requete).operationsValidees().get(0).idTransaction();
    }

    private static TransactionUpdateRequestDto correction(String montant) {
        return new TransactionUpdateRequestDto(LocalDate.of(2027, 1, 22), LocalDate.of(2027, 1, 21), "Libellé", "Obs", 0.0, null,
                null, montant == null ? null : new BigDecimal(montant), null, null);
    }

    // --- Remboursement automatique -------------------------------------------------------------------------------------

    @Test
    @DisplayName("Créer un déblocage crée un remboursement prévu : même montant, émis à l'échéance, libellé préfixé, même observation")
    void remboursementAutomatique() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");

        RemboursementCreditSpotResponseDto auto = remboursementAuto(credit.id());

        assertThat(auto.statut()).isEqualTo(StatutRemboursementCreditSpot.PREVU);
        assertThat(auto.montant()).isEqualByComparingTo("250000.00");
        assertThat(auto.dateEmission()).isEqualTo(LocalDate.of(2027, 1, 10));
        assertThat(auto.libelle()).isEqualTo("Remboursement – Tirage chantier");
        assertThat(auto.observation()).isEqualTo("Premier tirage");
        assertThat(auto.banqueId()).isEqualTo(banqueId);

        // Aucun lien : modifier le déblocage ne touche pas le remboursement, ni n'en crée un autre.
        deblocageController.modifier(d.id(), new DeblocageCreditSpotRequestDto(credit.id(), "Autre", "Autre obs",
                new BigDecimal("300000.00"), LocalDate.of(2026, 12, 12), LocalDate.of(2027, 2, 1)));
        assertThat(controller.getById(auto.id()).getBody().montant()).isEqualByComparingTo("250000.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM remboursement_credit_spot WHERE credit_spot_id = ?", Integer.class,
                credit.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("Le libellé automatique est tronqué à 255 caractères")
    void libelleAutomatiqueTronque() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        deblocageController.creer(new DeblocageCreditSpotRequestDto(credit.id(), "x".repeat(255), "O", new BigDecimal("10.00"),
                LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10)));

        assertThat(remboursementAuto(credit.id()).libelle()).hasSize(255).startsWith("Remboursement – x");
    }

    // --- Saisie -------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("Les champs obligatoires et leurs bornes sont validés (montant > 0 et deux décimales)")
    void validationDesChamps() {
        var validateur = Validation.buildDefaultValidatorFactory().getValidator();
        var messages = validateur.validate(new RemboursementCreditSpotRequestDto(null, " ", "", BigDecimal.ZERO, null))
                .stream().map(v -> v.getMessage()).toList();

        assertThat(messages).contains("Le crédit spot est obligatoire", "Le libellé est obligatoire", "L'observation est obligatoire",
                "Le montant doit être supérieur à zéro", "La date d'émission est obligatoire");
        assertThat(validateur.validate(new RemboursementCreditSpotRequestDto(1L, "L", "O", new BigDecimal("1.123"), DEBUT))
                .stream().map(v -> v.getMessage())).contains("Le montant admet au plus deux décimales");
        assertThat(validateur.validate(demande(1L, "10.50"))).isEmpty();
    }

    @Test
    @DisplayName("Saisie : les remboursements (prévus et payés) ne dépassent pas les déblocages ; la modification ne se compte pas deux fois")
    void saisieBorneeParLesDeblocages() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        deblocage(credit.id(), "300000.00");
        RemboursementCreditSpotResponseDto auto = remboursementAuto(credit.id());

        assertThatThrownBy(() -> remboursement(credit.id(), "0.01"))
                .isInstanceOf(ValidationException.class).hasMessageContaining("au-delà de ses déblocages");

        var reduit = controller.modifier(auto.id(), demande(credit.id(), "200000.00")).getBody();
        assertThat(reduit.montant()).isEqualByComparingTo("200000.00");
        assertThat(remboursement(credit.id(), "100000.00").statut()).isEqualTo(StatutRemboursementCreditSpot.PREVU);
        assertThat(controller.modifier(auto.id(), demande(credit.id(), "200000.00")).getBody().montant()).isEqualByComparingTo("200000.00");
        assertThatThrownBy(() -> controller.modifier(auto.id(), demande(credit.id(), "200000.01")))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Un crédit archivé ne reçoit plus de remboursement")
    void creditArchive() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        creditController.archiver(credit.id());

        assertThatThrownBy(() -> remboursement(credit.id(), "10.00")).isInstanceOf(ValidationException.class).hasMessageContaining("archivé");
    }

    // --- Validation et transaction ------------------------------------------------------------------------------------

    @Test
    @DisplayName("Paiement : refusé tant que les déblocages payés ne le couvrent pas ; puis décaissement du montant, statut PAYE")
    void validation() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());
        long rapprochement = rapprochement(banqueId);

        assertThatThrownBy(() -> valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement))
                .isInstanceOf(ValidationException.class).hasMessageContaining("payés");

        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        long transactionId = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);

        assertThat(jdbc.queryForObject("SELECT debit FROM transaction WHERE id = ?", BigDecimal.class, transactionId)).isEqualByComparingTo("250000.00");
        assertThat(jdbc.queryForObject("SELECT credit FROM transaction WHERE id = ?", BigDecimal.class, transactionId)).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT transaction_source FROM transaction WHERE id = ?", String.class, transactionId))
                .isEqualTo("CREDIT_SPOT_REMBOURSEMENT");
        RemboursementCreditSpotResponseDto paye = controller.getById(r.id()).getBody();
        assertThat(paye.statut()).isEqualTo(StatutRemboursementCreditSpot.PAYE);
        assertThat(paye.dateValeur()).isEqualTo(LocalDate.of(2027, 1, 22));
        assertThat(paye.dateOperation()).isEqualTo(LocalDate.of(2027, 1, 21));
        assertThat(paye.libelle()).isEqualTo("Libellé validation");

        assertThatThrownBy(() -> controller.modifier(r.id(), demande(credit.id(), "10.00")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("transaction");
        connecter(ADMIN);
        assertThatThrownBy(() -> controller.supprimer(r.id())).isInstanceOf(ValidationException.class).hasMessageContaining("payé");
    }

    @Test
    @DisplayName("Modifier la transaction propage le montant au remboursement, sans dépasser les déblocages payés")
    void modificationDepuisLaTransaction() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());
        controller.modifier(r.id(), demande(credit.id(), "200000.00"));
        long rapprochement = rapprochement(banqueId);
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        long transactionId = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);

        transactionService.updateTransactionById(transactionId, correction("240000.00"));
        assertThat(controller.getById(r.id()).getBody().montant()).isEqualByComparingTo("240000.00");
        assertThat(controller.getById(r.id()).getBody().libelle()).isEqualTo("Libellé");

        assertThatThrownBy(() -> transactionService.updateTransactionById(transactionId, correction("250000.01")))
                .isInstanceOf(ValidationException.class);
        assertThat(controller.getById(r.id()).getBody().montant()).isEqualByComparingTo("240000.00");
    }

    @Test
    @DisplayName("Retour à « prévu » : uniquement en annulant la transaction ; refusé si le crédit est archivé")
    void annulationDeLaTransaction() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());
        long rapprochement = rapprochement(banqueId);
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        long transactionId = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);

        creditController.archiver(credit.id());
        assertThatThrownBy(() -> validationController.annulerTransaction(transactionId)).isInstanceOf(ValidationException.class).hasMessageContaining("archivé");
        jdbc.update("UPDATE credit_spot SET statut = 'ACTIF' WHERE id = ?", credit.id());

        validationController.annulerTransaction(transactionId);
        RemboursementCreditSpotResponseDto prevu = controller.getById(r.id()).getBody();
        assertThat(prevu.statut()).isEqualTo(StatutRemboursementCreditSpot.PREVU);
        assertThat(prevu.dateOperation()).isNull();
        assertThat(prevu.dateValeur()).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE id = ?", Integer.class, transactionId)).isZero();
    }

    @Test
    @DisplayName("Suppression : réservée à l'administrateur système, remboursement prévu")
    void suppression() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        deblocage(credit.id(), "100000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());

        assertThatThrownBy(() -> controller.supprimer(r.id())).isInstanceOf(AccessDeniedException.class);

        connecter(ADMIN);
        controller.supprimer(r.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM remboursement_credit_spot WHERE id = ?", Integer.class, r.id())).isZero();
    }

    @Test
    @DisplayName("Sans droit Finance ni administrateur : création, lecture, recherche et exports refusés")
    void droits() {
        connecter("DEPT_RH:MEMBER");

        assertThatThrownBy(() -> controller.creer(demande(1L, "10"))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.getById(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.rechercher(criteres(null), PageRequest.of(0, 10))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.exporterExcel(null)).isInstanceOf(AccessDeniedException.class);
    }

    private static RemboursementCreditSpotSearchDto criteres(Long banqueId) {
        return new RemboursementCreditSpotSearchDto(banqueId, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("La recherche filtre (libellé, statut, montant) et les exports PDF et Excel reprennent les mêmes critères")
    void recherche_et_exports() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        deblocage(credit.id(), "500000.00");
        controller.modifier(remboursementAuto(credit.id()).id(), demande(credit.id(), "100000.00"));
        RemboursementCreditSpotResponseDto solde = controller.creer(new RemboursementCreditSpotRequestDto(credit.id(), "Solde final",
                "Clôture du tirage", new BigDecimal("400000.00"), LocalDate.of(2027, 2, 10))).getBody();

        var parLibelle = new RemboursementCreditSpotSearchDto(banqueId, null, "solde", null, null, null, null, null, null, null, null, null, null);
        assertThat(controller.rechercher(parLibelle, PageRequest.of(0, 10)).getBody().getContent())
                .extracting(RemboursementCreditSpotResponseDto::id).containsExactly(solde.id());
        var parMontant = new RemboursementCreditSpotSearchDto(banqueId, null, null, null, null, new BigDecimal("300000"), null, null, null,
                null, null, null, null);
        assertThat(controller.rechercher(parMontant, PageRequest.of(0, 10)).getBody().getContent()).hasSize(1);
        var payes = new RemboursementCreditSpotSearchDto(banqueId, null, null, null, StatutRemboursementCreditSpot.PAYE, null, null, null,
                null, null, null, null, null);
        assertThat(controller.rechercher(payes, PageRequest.of(0, 10)).getBody().getTotalElements()).isZero();
        assertThat(controller.rechercher(criteres(banqueId), PageRequest.of(0, 10)).getBody().getTotalElements()).isEqualTo(2);

        assertThat(controller.exporterPdf(criteres(banqueId)).getBody()).startsWith("%PDF".getBytes());
        assertThat(controller.exporterExcel(criteres(banqueId)).getBody()).isNotEmpty();
    }

    @Test
    @DisplayName("Récapitulatif : un remboursement prévu y figure en décaissement, daté de son émission ; payé, il en sort")
    void vueRecapitulatif() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());

        var ligne = jdbc.queryForMap("SELECT sens, montant, date_reference, banque_id FROM v_recapitulatif_encours "
                + "WHERE source_type = 'CREDIT_SPOT_REMBOURSEMENT' AND entity_id = ?", r.id());
        assertThat(ligne.get("sens")).isEqualTo("DECAISSEMENT");
        assertThat(((BigDecimal) ligne.get("montant"))).isEqualByComparingTo("250000.00");
        assertThat(ligne.get("date_reference").toString()).isEqualTo("2027-01-10");
        assertThat(((Number) ligne.get("banque_id")).longValue()).isEqualTo(banqueId);

        long rapprochement = rapprochement(banqueId);
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM v_recapitulatif_encours WHERE source_type = 'CREDIT_SPOT_REMBOURSEMENT' "
                + "AND entity_id = ?", Integer.class, r.id())).isZero();
    }

    // --- Effets sur les déblocages ------------------------------------------------------------------------------------

    @Test
    @DisplayName("Plafond daté (GBAN-84) : un remboursement libère le plafond à sa date ; le réduire, le reporter, le déplacer ou le supprimer est refusé au-delà")
    void plafondDate() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        // 1 000 000 du 10/12 au 10/01 (remboursement automatique au 10/01).
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "1000000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());

        // Un second tirage avant le 10/01 ferait 1 000 000 + 1 : refusé, même si son remboursement suit.
        assertThatThrownBy(() -> deblocage(credit.id(), "1.00", LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 5)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond").hasMessageContaining("le 20/12/2026");
        // Émis le jour du remboursement, il prend la place libérée : accepté.
        deblocage(credit.id(), "400000.00", LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10));

        // Au 10/01, l'encours vaut 1 000 000 − 1 000 000 + 400 000 = 400 000 : le remboursement ne baisse pas sous 400 000.
        assertThatThrownBy(() -> controller.modifier(r.id(), demandeLe(credit.id(), "399999.99", LocalDate.of(2027, 1, 10))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        // Reporté au 20/01, il laisserait 1 400 000 au 10/01 : refusé.
        assertThatThrownBy(() -> controller.modifier(r.id(), demandeLe(credit.id(), "1000000.00", LocalDate.of(2027, 1, 20))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        long autreCredit = credit(banqueId, "1000000.00").id();
        deblocage(autreCredit, "500000.00");
        assertThatThrownBy(() -> controller.modifier(r.id(), demandeLe(autreCredit, "500000.00", LocalDate.of(2027, 1, 10))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        connecter(ADMIN);
        assertThatThrownBy(() -> controller.supprimer(r.id())).isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        connecter(FINANCE);
        // Avancé au 05/01 : l'encours baisse plus tôt, permis.
        assertThat(controller.modifier(r.id(), demandeLe(credit.id(), "1000000.00", LocalDate.of(2027, 1, 5))).getBody().dateEmission())
                .isEqualTo(LocalDate.of(2027, 1, 5));

        // Payés le 22/01 : déblocage et remboursement comptent à leur date de valeur ; baisser la transaction du
        // remboursement au-delà de ce que le second tirage laisse est refusé.
        long rapprochement = rapprochement(banqueId);
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        long transactionRemboursement = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);
        assertThatThrownBy(() -> transactionService.updateTransactionById(transactionRemboursement, correction("399999.99")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        transactionService.updateTransactionById(transactionRemboursement, correction("420000.00"));
        assertThat(controller.getById(r.id()).getBody().montant()).isEqualByComparingTo("420000.00");
    }

    @Test
    @DisplayName("Dates (GBAN-84) : remboursement émis dès le début du crédit, payé à une date de valeur qui ne précède pas son émission")
    void dates() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        deblocage(credit.id(), "300000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());

        assertThatThrownBy(() -> controller.creer(demandeLe(credit.id(), "1.00", DEBUT.minusDays(1))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("date de début du crédit spot (01/12/2026)");
        // Après la fin du crédit : permis.
        controller.modifier(r.id(), demandeLe(credit.id(), "299999.00", LocalDate.of(2026, 12, 12)));
        RemboursementCreditSpotResponseDto tardif = controller.creer(demandeLe(credit.id(), "1.00", FIN.plusDays(10))).getBody();

        // La date de début du crédit ne dépasse pas l'émission d'un remboursement. Depuis la chronologie datée (GBAN-87), un
        // remboursement ne précède plus son déblocage : seule une donnée antérieure peut le placer avant, on la simule.
        jdbc.update("UPDATE remboursement_credit_spot SET date_emission = '2026-12-05' WHERE id = ?", r.id());
        assertThatThrownBy(() -> creditController.modifier(credit.id(), new CreditSpotRequestDto(banqueId,
                new BigDecimal("1000000.00"), new BigDecimal("5.5"), LocalDate.of(2026, 12, 8), FIN)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("émis le 05/12/2026");
        assertThat(creditController.modifier(credit.id(), new CreditSpotRequestDto(banqueId, new BigDecimal("1000000.00"),
                new BigDecimal("5.5"), LocalDate.of(2026, 12, 5), FIN)).getBody().dateDebut()).isEqualTo(LocalDate.of(2026, 12, 5));

        // Paiement : la date de valeur (22/01/2027) précède l'émission du remboursement tardif (11/03/2027) : refusé.
        long rapprochement = rapprochement(banqueId);
        assertThatThrownBy(() -> valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, tardif.id(), banqueId, rapprochement))
                .isInstanceOf(ValidationException.class).hasMessageContaining("ne peut pas précéder la date d'émission");
    }

    @Test
    @DisplayName("GBAN-87 : chronologie datée, un remboursement ne précède pas les déblocages qui le couvrent ; un fait bancaire n'est jamais refusé")
    void chronologieDatee() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        // 300 000 émis le 10/12, remboursement automatique au 10/01, ramené à 200 000 pour laisser place à un anticipé.
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "300000.00");
        RemboursementCreditSpotResponseDto auto = remboursementAuto(credit.id());
        controller.modifier(auto.id(), demandeLe(credit.id(), "200000.00", LocalDate.of(2027, 1, 10)));

        // Les totaux tiennent (300 000 de chaque côté), mais le 05/12 rien n'est encore débloqué : refusé.
        assertThatThrownBy(() -> controller.creer(demandeLe(credit.id(), "100000.00", LocalDate.of(2026, 12, 5))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 05/12/2026")
                .hasMessageContaining("dépasseraient ses déblocages de 100 000,00 DH")
                .hasMessageContaining("ne peut pas précéder les déblocages qui le couvrent");
        // Le jour du déblocage : couvert, accepté.
        RemboursementCreditSpotResponseDto anticipe = controller.creer(demandeLe(credit.id(), "100000.00", LocalDate.of(2026, 12, 10)))
                .getBody();
        // L'avancer d'un jour, ou reporter le déblocage, le découvrirait : refusé.
        assertThatThrownBy(() -> controller.modifier(anticipe.id(), demandeLe(credit.id(), "100000.00", LocalDate.of(2026, 12, 9))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 09/12/2026");
        assertThatThrownBy(() -> deblocageController.modifier(d.id(), new DeblocageCreditSpotRequestDto(credit.id(), "Tirage chantier",
                "Premier tirage", new BigDecimal("300000.00"), LocalDate.of(2026, 12, 15), LocalDate.of(2027, 1, 10))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 10/12/2026")
                .hasMessageContaining("dépasseraient ses déblocages");

        // Le déblocage payé à une valeur tardive (12/12) laisse l'anticipé à découvert : le paiement, fait bancaire, passe.
        long rapprochement = rapprochement(banqueId);
        var requete = new BatchValidationRequestDto(TransactionSource.CREDIT_SPOT_DEBLOCAGE, null, banqueId, List.of(d.id()),
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 12), 0.0, null, "Obs", "Libellé", rapprochement, null, null, null);
        batchValidation.processBatch(requete);
        assertThat(deblocageController.getById(d.id()).getBody().dateValeur()).isEqualTo(LocalDate.of(2026, 12, 12));
        // Modifier l'anticipé sans aggraver le découvert reste permis ; l'aggraver (montant relevé ailleurs) non.
        assertThat(controller.modifier(anticipe.id(), new RemboursementCreditSpotRequestDto(credit.id(), "Retour banque",
                "Observation corrigée", new BigDecimal("100000.00"), LocalDate.of(2026, 12, 10))).getBody().observation())
                .isEqualTo("Observation corrigée");
        assertThatThrownBy(() -> controller.modifier(anticipe.id(), demandeLe(credit.id(), "100000.00", LocalDate.of(2026, 12, 9))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 09/12/2026");
    }

    @Test
    @DisplayName("Un déblocage ne baisse pas, ni ne redevient prévu, sous ses remboursements (tous statuts, puis payés)")
    void couvertureDesRemboursements() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());

        assertThatThrownBy(() -> deblocageController.modifier(d.id(), new DeblocageCreditSpotRequestDto(credit.id(), "L", "O",
                new BigDecimal("249999.99"), LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("remboursement prévu");

        long rapprochement = rapprochement(banqueId);
        long transactionDeblocage = valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement);
        long transactionRemboursement = valider(TransactionSource.CREDIT_SPOT_REMBOURSEMENT, r.id(), banqueId, rapprochement);

        assertThatThrownBy(() -> validationController.annulerTransaction(transactionDeblocage))
                .isInstanceOf(ValidationException.class).hasMessageContaining("transaction d'un remboursement payé");
        validationController.annulerTransaction(transactionRemboursement);
        validationController.annulerTransaction(transactionDeblocage);
        assertThat(deblocageController.getById(d.id()).getBody().statut().name()).isEqualTo("PREVU");
    }

    // --- GBAN-69 : garde du crédit ------------------------------------------------------------------------------------

    @Test
    @DisplayName("Crédit avec mouvements : banque figée, plafond ≥ encours prévisionnel le plus haut, période contenant chaque déblocage ; taux libre")
    void gardeDeLaModificationDuCredit() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        deblocage(credit.id(), "600000.00");
        // Sans son remboursement automatique, l'encours prévisionnel reste à 600 000 dès le 10/12.
        connecter(ADMIN);
        controller.supprimer(remboursementAuto(credit.id()).id());
        connecter(FINANCE);

        assertThatThrownBy(() -> creditController.modifier(credit.id(),
                new CreditSpotRequestDto(banque(),new BigDecimal("1000000.00"), new BigDecimal("5.5"), DEBUT, FIN)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("banque");
        assertThatThrownBy(() -> creditController.modifier(credit.id(),
                new CreditSpotRequestDto(banqueId, new BigDecimal("599999.99"), new BigDecimal("5.5"), DEBUT, FIN)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 10/12/2026");
        assertThatThrownBy(() -> creditController.modifier(credit.id(),
                new CreditSpotRequestDto(banqueId, new BigDecimal("1000000.00"), new BigDecimal("5.5"), LocalDate.of(2026, 12, 11), FIN)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("Tirage chantier");

        var modifie = creditController.modifier(credit.id(), new CreditSpotRequestDto(banqueId, new BigDecimal("600000.00"),
                new BigDecimal("7.25"), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10))).getBody();
        assertThat(modifie.plafond()).isEqualByComparingTo("600000.00");
        assertThat(modifie.tauxAnnuel()).isEqualByComparingTo("7.25");

        // Sans mouvement, la banque change librement.
        CreditSpotResponseDto vierge = credit(banqueId, "1000.00");
        long autre = banque();
        assertThat(creditController.modifier(vierge.id(), new CreditSpotRequestDto(autre, new BigDecimal("10.00"), BigDecimal.ONE, DEBUT, FIN))
                .getBody().banqueId()).isEqualTo(autre);
    }

    @Test
    @DisplayName("Un crédit ne s'archive pas avec un remboursement prévu, et ne se supprime pas avec un remboursement")
    void archivageEtSuppressionAvecRemboursements() {
        connecter(ADMIN);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "100000.00");
        RemboursementCreditSpotResponseDto r = remboursementAuto(credit.id());
        valider(TransactionSource.CREDIT_SPOT_DEBLOCAGE, d.id(), banqueId, rapprochement(banqueId));

        assertThatThrownBy(() -> creditController.archiver(credit.id()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("remboursement est encore prévu");

        // Crédit sans déblocage mais avec un remboursement (inséré directement) : suppression refusée.
        CreditSpotResponseDto seul = credit(banqueId, "1000.00");
        jdbc.update("INSERT INTO remboursement_credit_spot (credit_spot_id, libelle, observation, montant, date_emission, statut, "
                + "created_at, updated_at) VALUES (?, 'L', 'O', 1, '2027-01-01', 'PREVU', now(), now())", seul.id());
        assertThatThrownBy(() -> creditController.supprimer(seul.id()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("remboursements");
        assertThat(r.statut()).isEqualTo(StatutRemboursementCreditSpot.PREVU);
    }
}
