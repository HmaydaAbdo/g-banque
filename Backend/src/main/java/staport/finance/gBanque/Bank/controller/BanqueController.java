package staport.finance.gBanque.Bank.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.Bank.dtos.request.BanqueRequest;
import staport.finance.gBanque.Bank.dtos.request.BanqueSearchCriteria;
import staport.finance.gBanque.Bank.dtos.request.DemandeManuscriteRequest;
import staport.finance.gBanque.Bank.dtos.request.EmailsCourrierRequest;
import staport.finance.gBanque.Bank.dtos.response.BankAccueilResponse;
import staport.finance.gBanque.Bank.dtos.response.BanqueResponse;
import staport.finance.gBanque.Bank.dtos.response.EmailsCourrierBanqueResponse;
import staport.finance.gBanque.Bank.exceptions.BanqueExceptionHandler;
import staport.finance.gBanque.Bank.services.BankAccueilAggregatorService;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.common.PageableUtils;
import staport.finance.gBanque.recapitulatif.enums.PeriodeRecap;
import java.util.List;

/**
 * REST controller for the Banque module.
 *
 * Injects {@link IBanqueService} (DIP — never the concrete implementation).
 * Exception handling is delegated to {@link BanqueExceptionHandler}.
 * No business logic lives here.
 *
 * <p>RBAC par méthode (pas au niveau classe — restrictions non uniformes) :
 * <ul>
 *   <li>Lecture liste/détail ({@code GET /banques}, {@code GET /banques/{id}}) — tout authentifié :
 *       données de référence utilisées par d'autres modules (dropdowns).</li>
 *   <li>Accueil info ({@code GET /banques/accueil-info[/{id}]}) — Finance ou SYSTEM_ADMIN :
 *       tableau de bord Finance uniquement.</li>
 *   <li>Création/mise à jour — Finance ou SYSTEM_ADMIN.</li>
 *   <li>Suppression — SYSTEM_ADMIN uniquement.</li>
 * </ul>
 */
@Tag(name = "Comptes bancaires", description = "Gestion des comptes bancaires et tableau de bord Finance")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/banques")
public class BanqueController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";

    private static final String SYSTEM_ADMIN    = "hasAuthority('SYSTEM_ADMIN')";
    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS = FINANCE_OR_ADMIN
            + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    private static final String AUTHENTICATED   = "isAuthenticated()";

    private final IBanqueService banqueService;
    private final BankAccueilAggregatorService accueilAggregatorService;

    public BanqueController(IBanqueService banqueService, BankAccueilAggregatorService accueilAggregatorService) {
        this.banqueService = banqueService;
        this.accueilAggregatorService = accueilAggregatorService;
    }

    // ── Create ───────────────────────────────────────────────────────────────

    @Operation(summary = "Créer une banque", description = "Requiert un logo (multipart) et un solde initial (>= 0), utilisé comme solde de début du premier rapprochement. Réservé Finance / SYSTEM_ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Banque créée"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou logo manquant"),
            @ApiResponse(responseCode = "409", description = "Numéro de compte déjà existant")
    })
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<BanqueResponse> createBanque(
            @Valid @RequestPart("banque") BanqueRequest request,
            @RequestPart("logoFile") MultipartFile logoFile) {

        BanqueResponse created = banqueService.createBanque(request, logoFile);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    @Operation(summary = "Détail d'une banque par ID")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Banque introuvable")
    })
    @GetMapping("/{id}")
    @PreAuthorize(AUTHENTICATED)
    public ResponseEntity<BanqueResponse> getBanqueById(@PathVariable Long id) {
        return ResponseEntity.ok(banqueService.getBanqueById(id));
    }

    @Operation(summary = "Liste paginée des banques")
    @Parameter(name = "nom",             description = "Filtre LIKE sur le nom")
    @Parameter(name = "numeroDeCompte",  description = "Filtre LIKE sur le numéro de compte")
    @GetMapping
    @PreAuthorize(AUTHENTICATED)
    public ResponseEntity<Page<BanqueResponse>> getAllBanques(
            @RequestParam(defaultValue = "0")    int page,
            @RequestParam(defaultValue = "10")   int size,
            @RequestParam(defaultValue = "id")   String[] sort,
            @ModelAttribute BanqueSearchCriteria searchCriteria) {

        String         sortField = sort[0];
        Sort.Direction direction = (sort.length > 1)
                ? Sort.Direction.fromOptionalString(sort[1]).orElse(Sort.Direction.ASC)
                : Sort.Direction.ASC;

        Pageable pageable = PageRequest.of(page, PageableUtils.clampSize(size), Sort.by(direction, sortField));
        return ResponseEntity.ok(banqueService.getAllBanques(searchCriteria, pageable));
    }

    @Operation(
            summary = "Tableau de bord Finance — toutes les banques",
            description = "Agrège solde, transactions en attente, LCN et virements échus par banque. " +
                    "La projection (encours, solde prévu, disponibilité prévue) va jusqu'à l'horizon " +
                    "`periode` : FIN_DE_MOIS (défaut) ou FIN_DE_TRIMESTRE. Réservé Finance / SYSTEM_ADMIN."
    )
    @GetMapping("/accueil-info")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<List<BankAccueilResponse>> getAccueilBankInformation(
            @RequestParam(defaultValue = "FIN_DE_MOIS") PeriodeRecap periode) {
        return ResponseEntity.ok(accueilAggregatorService.getAccueilBankInfo(periode));
    }

    @Operation(
            summary = "Tableau de bord Finance — une banque",
            description = "Même agrégation que /accueil-info, restreinte à la banque indiquée."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Banque introuvable")
    })
    @GetMapping("/accueil-info/{banqueId}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<BankAccueilResponse> getAccueilBankInformationById(
            @PathVariable Long banqueId,
            @RequestParam(defaultValue = "FIN_DE_MOIS") PeriodeRecap periode) {
        return ResponseEntity.ok(accueilAggregatorService.getAccueilBankInfoById(banqueId, periode));
    }

    // ── Update ───────────────────────────────────────────────────────────────

    @Operation(summary = "Mettre à jour une banque", description = "logoFile optionnel — omis = logo inchangé.")
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "404", description = "Banque introuvable"),
            @ApiResponse(responseCode = "409", description = "Tentative de modification du numéro de compte (immuable)")
    })
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<BanqueResponse> updateBanque(
            @PathVariable Long id,
            @Valid @RequestPart("banque") BanqueRequest request,
            @RequestPart(value = "logoFile", required = false) MultipartFile logoFile) {

        return ResponseEntity.ok(banqueService.updateBanque(id, request, logoFile));
    }

    // ── E-mails du courrier des cautions (GBAN-83) ──────────────────────────

    @Operation(summary = "Adresses e-mail du courrier des demandes de caution, par banque",
            description = "Affichées dans « Les Cautions › Paramètres », onglet Courrier aux banques.")
    @GetMapping("/emails-courrier")
    @PreAuthorize(CAUTION_ACCESS)
    public List<EmailsCourrierBanqueResponse> listerEmailsCourrier() {
        return banqueService.listerEmailsCourrier();
    }

    @Operation(summary = "Modifier les adresses e-mail du courrier des demandes de caution d'une banque",
            description = "Finance ou administrateur système ; opération auditée.")
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Adresses invalides"),
            @ApiResponse(responseCode = "404", description = "Banque introuvable")
    })
    @PutMapping("/{id}/emails-courrier")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public EmailsCourrierBanqueResponse modifierEmailsCourrier(@PathVariable Long id,
                                                              @Valid @RequestBody EmailsCourrierRequest request) {
        return banqueService.modifierEmailsCourrier(id, request);
    }

    @Operation(summary = "Régler si une banque exige une demande de caution remplie à la main puis scannée",
            description = "Réservé à l'administrateur système ; opération auditée. Ne concerne que les demandes à modèle standard.")
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Valeur manquante"),
            @ApiResponse(responseCode = "404", description = "Banque introuvable")
    })
    @PutMapping("/{id}/demande-manuscrite")
    @PreAuthorize(SYSTEM_ADMIN)
    public EmailsCourrierBanqueResponse modifierDemandeManuscrite(@PathVariable Long id,
                                                                  @Valid @RequestBody DemandeManuscriteRequest request) {
        return banqueService.modifierDemandeManuscrite(id, request);
    }

    // ── Delete ───────────────────────────────────────────────────────────────

    @Operation(
            summary = "Supprimer une banque",
            description = "Réservé SYSTEM_ADMIN. Bloqué si des lignes fonctionnelles actives existent, si des transactions sont en attente, ou si le solde est non nul."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Banque supprimée"),
            @ApiResponse(responseCode = "404", description = "Banque introuvable"),
            @ApiResponse(responseCode = "409", description = "Transactions en attente ou solde non nul")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteBanque(@PathVariable Long id) {
        banqueService.deleteBanque(id);
        return ResponseEntity.noContent().build();
    }
}
