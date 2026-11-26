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
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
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
 * GBAN-67 : les déblocages de crédit spot — saisie et règles (dates, plafond net, crédit actif), validation en
 * rapprochement, modification depuis la transaction, retour à « prévu », suppression, gardes du crédit, droits et vue du
 * récapitulatif.
 */
class DeblocageCreditSpotIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong();
    private static final String FINANCE = "DEPT_Finance:MEMBER";
    private static final String ADMIN = "SYSTEM_ADMIN";
    private static final LocalDate DEBUT = LocalDate.of(2026, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2027, 3, 1);

    @Autowired private CreditSpotController creditController;
    @Autowired private DeblocageCreditSpotController controller;
    @Autowired private RemboursementCreditSpotController remboursementController;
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
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'DB" + n + "', 'Agence', 'BANQUE DEBL " + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private CreditSpotResponseDto credit(long banqueId, String plafond) {
        return creditController.creer(new CreditSpotRequestDto(banqueId, new BigDecimal(plafond), new BigDecimal("5.5"), DEBUT, FIN)).getBody();
    }

    private static DeblocageCreditSpotRequestDto demande(long creditId, String montant) {
        return new DeblocageCreditSpotRequestDto(creditId, "Tirage chantier", "Premier tirage", new BigDecimal(montant),
                LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 10));
    }

    private DeblocageCreditSpotResponseDto deblocage(long creditId, String montant) {
        return controller.creer(demande(creditId, montant)).getBody();
    }

    private long rapprochement(long banqueId) {
        return jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (" + banqueId + ", '2026-12-31', 'EN_COURS', now(), now()) RETURNING id", Long.class);
    }

    /** Valide le déblocage en rapprochement et renvoie l'identifiant de sa transaction. */
    private long valider(DeblocageCreditSpotResponseDto d, long rapprochementId) {
        var requete = new BatchValidationRequestDto(TransactionSource.CREDIT_SPOT_DEBLOCAGE, null, d.banqueId(), List.of(d.id()),
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 11), 0.0, null, "Obs validation", "Libellé validation",
                rapprochementId, null, null, null);
        return batchValidation.processBatch(requete).operationsValidees().get(0).idTransaction();
    }

    private TransactionUpdateRequestDto correction(String montant, LocalDate dateEmission) {
        return new TransactionUpdateRequestDto(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 11), "Libellé", "Obs", 0.0, null,
                null, montant == null ? null : new BigDecimal(montant), dateEmission, null);
    }

    @Test
    @DisplayName("Finance crée un déblocage : il est PREVU, rattaché au crédit et à sa banque, et se relit")
    void creation_et_lecture() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");

        DeblocageCreditSpotResponseDto cree = deblocage(credit.id(), "250000.00");

        assertThat(cree.statut()).isEqualTo(StatutDeblocageCreditSpot.PREVU);
        DeblocageCreditSpotResponseDto relu = controller.getById(cree.id()).getBody();
        assertThat(relu.creditSpotId()).isEqualTo(credit.id());
        assertThat(relu.banqueId()).isEqualTo(banqueId);
        assertThat(relu.montant()).isEqualByComparingTo("250000.00");
        assertThat(relu.dateOperation()).isNull();
        assertThat(relu.dateValeur()).isNull();
    }

    @Test
    @DisplayName("Les champs obligatoires et leurs bornes sont validés (montant > 0 et deux décimales)")
    void validationDesChamps() {
        var validateur = Validation.buildDefaultValidatorFactory().getValidator();
        var invalide = new DeblocageCreditSpotRequestDto(null, " ", "", new BigDecimal("0"), null, null);

        var messages = validateur.validate(invalide).stream().map(v -> v.getMessage()).toList();

        assertThat(messages).contains("Le crédit spot est obligatoire", "Le libellé est obligatoire", "L'observation est obligatoire",
                "Le montant doit être supérieur à zéro", "La date d'émission est obligatoire", "La date d'échéance est obligatoire");
        assertThat(validateur.validate(new DeblocageCreditSpotRequestDto(1L, "L", "O", new BigDecimal("10.123"), DEBUT, FIN))
                .stream().map(v -> v.getMessage())).contains("Le montant admet au plus deux décimales");
        assertThat(validateur.validate(demande(1L, "10.50"))).isEmpty();
    }

    @Test
    @DisplayName("L'échéance suit l'émission, et l'émission tombe dans la période du crédit")
    void regleDesDates() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        LocalDate emission = LocalDate.of(2026, 12, 10);

        assertThatThrownBy(() -> controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "L", "O", BigDecimal.TEN, emission, emission)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("échéance");
        assertThatThrownBy(() -> controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "L", "O", BigDecimal.TEN,
                DEBUT.minusDays(1), FIN)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("période du crédit");
        assertThatThrownBy(() -> controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "L", "O", BigDecimal.TEN,
                FIN.plusDays(1), FIN.plusDays(30))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("période du crédit");
    }

    @Test
    @DisplayName("Plafond refusé net : déblocages prévus et payés comptent, et la modification ne se compte pas deux fois")
    void plafondRefuseNet() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        DeblocageCreditSpotResponseDto premier = deblocage(credit.id(), "600000.00");
        // Plafond daté (GBAN-84) : les tirages ici se chevauchent ; on retire le remboursement automatique pour que le
        // premier reste dû au-delà de l'échéance du second.
        supprimerRemboursements(credit.id());
        connecter(FINANCE);

        assertThatThrownBy(() -> deblocage(credit.id(), "400000.01"))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        assertThat(deblocage(credit.id(), "400000.00").montant()).isEqualByComparingTo("400000.00");
        supprimerRemboursements(credit.id());
        connecter(FINANCE);

        // Le premier passe de 600 000 à 600 000 : à plafond atteint, il ne se compte pas lui-même en double.
        assertThat(controller.modifier(premier.id(), demande(credit.id(), "600000.00")).getBody().montant()).isEqualByComparingTo("600000.00");
        assertThatThrownBy(() -> controller.modifier(premier.id(), demande(credit.id(), "600000.01")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
    }

    @Test
    @DisplayName("Plafond daté (GBAN-84) : deux tirages qui se chevauchent sont refusés, un tirage émis au remboursement du premier passe")
    void plafondDate() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "300000.00");
        // 300 000 du 10/12 au 10/01, remboursé automatiquement le 10/01.
        deblocage(credit.id(), "300000.00");

        assertThatThrownBy(() -> controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "Second", "Chevauche",
                new BigDecimal("300000.00"), LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 20))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("serait dépassé le 20/12/2026").hasMessageContaining("600 000");
        var suivant = controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "Second", "Après le premier",
                new BigDecimal("300000.00"), LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10))).getBody();
        assertThat(suivant.montant()).isEqualByComparingTo("300000.00");
        // L'avancer avant le 10/01 le ferait chevaucher le premier : refusé.
        assertThatThrownBy(() -> controller.modifier(suivant.id(), new DeblocageCreditSpotRequestDto(credit.id(), "Second",
                "Avancé", new BigDecimal("300000.00"), LocalDate.of(2027, 1, 9), LocalDate.of(2027, 2, 10))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("le 09/01/2027");
    }

    @Test
    @DisplayName("Un crédit archivé ne reçoit plus de déblocage ; il ne s'archive pas tant qu'un déblocage est prévu")
    void creditArchive_et_archivageRefuse() {
        connecter(FINANCE);
        CreditSpotResponseDto credit = credit(banque(), "1000000.00");
        deblocage(credit.id(), "100000.00");

        assertThatThrownBy(() -> creditController.archiver(credit.id()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("déblocage est encore prévu");

        CreditSpotResponseDto sansDeblocage = credit(banque(), "1000000.00");
        creditController.archiver(sansDeblocage.id());
        assertThatThrownBy(() -> deblocage(sansDeblocage.id(), "100000.00"))
                .isInstanceOf(ValidationException.class).hasMessageContaining("archivé");
    }

    @Test
    @DisplayName("Un crédit qui a des déblocages ne se supprime pas ; sans déblocage il se supprime")
    void suppressionDuCredit() {
        connecter(ADMIN);
        CreditSpotResponseDto avec = credit(banque(), "1000000.00");
        deblocage(avec.id(), "100000.00");
        CreditSpotResponseDto sans = credit(banque(), "1000000.00");

        assertThatThrownBy(() -> creditController.supprimer(avec.id()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("déblocages");
        creditController.supprimer(sans.id());
    }

    /** Supprime (administrateur) les remboursements du crédit, dont le remboursement automatique créé avec le déblocage. */
    private void supprimerRemboursements(long creditId) {
        connecter(ADMIN);
        jdbc.queryForList("SELECT id FROM remboursement_credit_spot WHERE credit_spot_id = ?", Long.class, creditId)
                .forEach(id -> remboursementController.supprimer(id));
    }

    @Test
    @DisplayName("Un déblocage prévu se modifie en entier, crédit compris : les contrôles portent sur le nouveau crédit")
    void modificationDuCredit() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto petit = credit(banqueId, "100000.00");
        CreditSpotResponseDto grand = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(grand.id(), "300000.00");

        // Le crédit quitté garderait un remboursement de 300 000 sans déblocage : refusé.
        assertThatThrownBy(() -> controller.modifier(d.id(), demande(petit.id(), "90000.00")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("remboursements");
        supprimerRemboursements(grand.id());
        connecter(FINANCE);

        assertThatThrownBy(() -> controller.modifier(d.id(), demande(petit.id(), "300000.00")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        var modifie = controller.modifier(d.id(), new DeblocageCreditSpotRequestDto(petit.id(), "Nouveau libellé", "Nouvelle obs",
                new BigDecimal("90000.00"), LocalDate.of(2026, 12, 20), LocalDate.of(2027, 2, 1))).getBody();
        assertThat(modifie.creditSpotId()).isEqualTo(petit.id());
        assertThat(modifie.libelle()).isEqualTo("Nouveau libellé");
        assertThat(modifie.montant()).isEqualByComparingTo("90000.00");
    }

    @Test
    @DisplayName("Validation : la transaction est un encaissement du montant, le déblocage passe PAYE avec les dates de la transaction")
    void validation() {
        connecter(FINANCE);
        long banqueId = banque();
        DeblocageCreditSpotResponseDto d = deblocage(credit(banqueId, "1000000.00").id(), "250000.00");

        long transactionId = valider(d, rapprochement(banqueId));

        assertThat(jdbc.queryForObject("SELECT credit FROM transaction WHERE id = ?", BigDecimal.class, transactionId)).isEqualByComparingTo("250000.00");
        assertThat(jdbc.queryForObject("SELECT debit FROM transaction WHERE id = ?", BigDecimal.class, transactionId)).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT transaction_source FROM transaction WHERE id = ?", String.class, transactionId))
                .isEqualTo("CREDIT_SPOT_DEBLOCAGE");
        DeblocageCreditSpotResponseDto paye = controller.getById(d.id()).getBody();
        assertThat(paye.statut()).isEqualTo(StatutDeblocageCreditSpot.PAYE);
        assertThat(paye.dateValeur()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(paye.dateOperation()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(paye.libelle()).isEqualTo("Libellé validation");
    }

    @Test
    @DisplayName("Validation : banque différente de celle du crédit refusée ; double validation refusée")
    void validationRefusee() {
        connecter(FINANCE);
        long banqueId = banque();
        DeblocageCreditSpotResponseDto d = deblocage(credit(banqueId, "1000000.00").id(), "250000.00");
        long rapprochement = rapprochement(banqueId);

        var autreBanque = new BatchValidationRequestDto(TransactionSource.CREDIT_SPOT_DEBLOCAGE, null, banque(), List.of(d.id()),
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 11), 0.0, null, "O", "L", rapprochement, null, null, null);
        assertThatThrownBy(() -> batchValidation.processBatch(autreBanque))
                .isInstanceOf(ValidationException.class).hasMessageContaining("banque");

        valider(d, rapprochement);
        assertThatThrownBy(() -> valider(d, rapprochement)).isInstanceOf(ValidationException.class).hasMessageContaining("déjà payé");
    }

    @Test
    @DisplayName("Un déblocage payé ne se modifie ni ne se supprime depuis sa fiche")
    void payeVerrouille() {
        connecter(ADMIN);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        valider(d, rapprochement(banqueId));

        assertThatThrownBy(() -> controller.modifier(d.id(), demande(credit.id(), "100000.00")))
                .isInstanceOf(ValidationException.class).hasMessageContaining("transaction");
        assertThatThrownBy(() -> controller.supprimer(d.id()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("payé");
    }

    @Test
    @DisplayName("Modifier la transaction propage montant, date d'émission, dates et libellé au déblocage ; le plafond et la période restent refusés net")
    void modificationDepuisLaTransaction() {
        connecter(FINANCE);
        long banqueId = banque();
        DeblocageCreditSpotResponseDto d = deblocage(credit(banqueId, "1000000.00").id(), "250000.00");
        long transactionId = valider(d, rapprochement(banqueId));

        // La date de valeur (12/12) ne peut pas précéder la date d'émission (GBAN-84).
        assertThatThrownBy(() -> transactionService.updateTransactionById(transactionId, correction("300000.00", LocalDate.of(2026, 12, 15))))
                .isInstanceOf(ValidationException.class).hasMessageContaining("ne peut pas précéder la date d'émission");
        transactionService.updateTransactionById(transactionId, correction("300000.00", LocalDate.of(2026, 12, 11)));

        DeblocageCreditSpotResponseDto relu = controller.getById(d.id()).getBody();
        assertThat(relu.montant()).isEqualByComparingTo("300000.00");
        assertThat(relu.dateEmission()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(relu.libelle()).isEqualTo("Libellé");

        // Plafond daté (GBAN-84) : le remboursement automatique n'intervient que le 10/01 ; payé le 12/12, 1 000 000,01 dépasse.
        assertThatThrownBy(() -> transactionService.updateTransactionById(transactionId, correction("1000000.01", null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("plafond");
        assertThatThrownBy(() -> transactionService.updateTransactionById(transactionId, correction(null, FIN.plusDays(1))))
                .isInstanceOf(ValidationException.class);
        assertThat(controller.getById(d.id()).getBody().montant()).isEqualByComparingTo("300000.00");
    }

    @Test
    @DisplayName("Retour à « prévu » : uniquement en annulant la transaction, qui efface les dates")
    void annulationDeLaTransaction() {
        connecter(FINANCE);
        long banqueId = banque();
        DeblocageCreditSpotResponseDto d = deblocage(credit(banqueId, "1000000.00").id(), "250000.00");
        long transactionId = valider(d, rapprochement(banqueId));

        validationController.annulerTransaction(transactionId);

        DeblocageCreditSpotResponseDto prevu = controller.getById(d.id()).getBody();
        assertThat(prevu.statut()).isEqualTo(StatutDeblocageCreditSpot.PREVU);
        assertThat(prevu.dateOperation()).isNull();
        assertThat(prevu.dateValeur()).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE id = ?", Integer.class, transactionId)).isZero();
    }

    @Test
    @DisplayName("Annulation de la transaction refusée si le crédit est archivé : la transaction est conservée")
    void annulation_creditArchive() {
        connecter(ADMIN);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        DeblocageCreditSpotResponseDto d = deblocage(credit.id(), "250000.00");
        long transactionId = valider(d, rapprochement(banqueId));
        supprimerRemboursements(credit.id());
        creditController.archiver(credit.id());

        assertThatThrownBy(() -> validationController.annulerTransaction(transactionId)).isInstanceOf(ValidationException.class).hasMessageContaining("archivé");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE id = ?", Integer.class, transactionId)).isEqualTo(1);
        assertThat(controller.getById(d.id()).getBody().statut()).isEqualTo(StatutDeblocageCreditSpot.PAYE);
    }

    @Test
    @DisplayName("Suppression : réservée à l'administrateur système, déblocage prévu seulement")
    void suppression() {
        connecter(FINANCE);
        DeblocageCreditSpotResponseDto d = deblocage(credit(banque(), "1000000.00").id(), "100000.00");

        assertThatThrownBy(() -> controller.supprimer(d.id())).isInstanceOf(AccessDeniedException.class);

        connecter(ADMIN);
        // Son remboursement automatique dépasserait les déblocages restants : refusé tant qu'il existe.
        assertThatThrownBy(() -> controller.supprimer(d.id())).isInstanceOf(ValidationException.class).hasMessageContaining("remboursements");
        supprimerRemboursements(d.creditSpotId());
        controller.supprimer(d.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM deblocage_credit_spot WHERE id = ?", Integer.class, d.id())).isZero();
    }

    @Test
    @DisplayName("Sans droit Finance ni administrateur : création, lecture, recherche et exports refusés")
    void droits() {
        connecter("DEPT_RH:MEMBER");

        assertThatThrownBy(() -> controller.creer(demande(1L, "10"))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.getById(1L)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.rechercher(new DeblocageCreditSpotSearchDto(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null), PageRequest.of(0, 10))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.exporterPdf(null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("La recherche filtre sur chaque champ, et les exports PDF et Excel reprennent les mêmes critères")
    void recherche_et_exports() {
        connecter(FINANCE);
        long banqueId = banque();
        CreditSpotResponseDto credit = credit(banqueId, "1000000.00");
        deblocage(credit.id(), "100000.00");
        DeblocageCreditSpotResponseDto gros = controller.creer(new DeblocageCreditSpotRequestDto(credit.id(), "Tirage exceptionnel",
                "Travaux phase 2", new BigDecimal("400000.00"), LocalDate.of(2027, 1, 5), LocalDate.of(2027, 2, 5))).getBody();

        assertThat(chercher(banqueId, "exceptionnel", null, null, null)).extracting(DeblocageCreditSpotResponseDto::id).containsExactly(gros.id());
        assertThat(chercher(banqueId, null, "phase 2", null, null)).extracting(DeblocageCreditSpotResponseDto::id).containsExactly(gros.id());
        assertThat(chercher(banqueId, null, null, new BigDecimal("300000"), null)).extracting(DeblocageCreditSpotResponseDto::id).containsExactly(gros.id());
        assertThat(chercher(banqueId, null, null, null, new BigDecimal("200000"))).hasSize(1);
        assertThat(chercher(banqueId, null, null, null, null)).hasSize(2);
        assertThat(controller.rechercher(new DeblocageCreditSpotSearchDto(banqueId, null, null, null, StatutDeblocageCreditSpot.PAYE, null,
                null, null, null, null, null, null, null, null, null), PageRequest.of(0, 10)).getBody().getTotalElements()).isZero();

        var criteres = new DeblocageCreditSpotSearchDto(banqueId, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        assertThat(controller.exporterPdf(criteres).getBody()).startsWith("%PDF".getBytes());
        assertThat(controller.exporterExcel(criteres).getBody()).isNotEmpty();
    }

    private List<DeblocageCreditSpotResponseDto> chercher(long banqueId, String libelle, String observation, BigDecimal min, BigDecimal max) {
        return controller.rechercher(new DeblocageCreditSpotSearchDto(banqueId, null, libelle, observation, null, min, max, null, null,
                null, null, null, null, null, null), PageRequest.of(0, 10)).getBody().getContent();
    }

    @Test
    @DisplayName("Récapitulatif : un déblocage prévu y figure en encaissement, daté de son émission avec son échéance ; payé, il en sort")
    void vueRecapitulatif() {
        connecter(FINANCE);
        long banqueId = banque();
        DeblocageCreditSpotResponseDto d = deblocage(credit(banqueId, "1000000.00").id(), "250000.00");

        var ligne = jdbc.queryForMap("SELECT sens, montant, date_reference, date_echeance_affichage, banque_id FROM v_recapitulatif_encours "
                + "WHERE source_type = 'CREDIT_SPOT_DEBLOCAGE' AND entity_id = ?", d.id());
        assertThat(ligne.get("sens")).isEqualTo("ENCAISSEMENT");
        assertThat(((BigDecimal) ligne.get("montant"))).isEqualByComparingTo("250000.00");
        assertThat(ligne.get("date_reference").toString()).isEqualTo("2026-12-10");
        assertThat(ligne.get("date_echeance_affichage").toString()).isEqualTo("2027-01-10");
        assertThat(((Number) ligne.get("banque_id")).longValue()).isEqualTo(banqueId);

        valider(d, rapprochement(banqueId));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM v_recapitulatif_encours WHERE source_type = 'CREDIT_SPOT_DEBLOCAGE' AND entity_id = ?",
                Integer.class, d.id())).isZero();
    }
}
