package staport.finance.gBanque.creditspot.controller;

import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.FormatExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.services.IRemboursementCreditSpotService;

/**
 * Autorisations (cf. {@code docs/rbac/README.md}, chapitre Crédit spot) : Finance ou administrateur pour créer, lire,
 * modifier et exporter ; suppression et retour à « prévu » réservés à l'administrateur système.
 */
@Tag(name = "Remboursements de crédit spot", description = "Décaissements rendus à la banque sur un crédit spot")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/remboursements-credit-spot")
public class RemboursementCreditSpotController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";
    private static final String INTROUVABLE = "Remboursement introuvable";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String COLONNES = "Colonnes à inclure, dans l'ordre de la liste (paramètre répétable) ; absent ou sans clé reconnue : toutes.";

    private final IRemboursementCreditSpotService service;

    public RemboursementCreditSpotController(IRemboursementCreditSpotService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un remboursement de crédit spot", description = "Toujours créé au statut PREVU.")
    @ApiResponse(responseCode = "400", description = "Crédit archivé, émission avant le début du crédit ou remboursements au-delà des déblocages")
    @ApiResponse(responseCode = "404", description = "Crédit spot introuvable")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RemboursementCreditSpotResponseDto> creer(@Valid @RequestBody RemboursementCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.creer(dto));
    }

    @Operation(summary = "Récupérer un remboursement de crédit spot")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RemboursementCreditSpotResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Recherche paginée des remboursements de crédit spot", description = "Filtres sur tous les champs de la liste.")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<RemboursementCreditSpotResponseDto>> rechercher(@RequestBody RemboursementCreditSpotSearchDto criteres,
                                                                           Pageable pageable) {
        return ResponseEntity.ok(service.rechercher(criteres, pageable));
    }

    @Operation(summary = "Modifier un remboursement de crédit spot", description = "Réservé à un remboursement PREVU ; le crédit peut changer.")
    @ApiResponse(responseCode = "400",
            description = "Remboursement payé, crédit archivé, émission avant le début du crédit, remboursements au-delà des déblocages ou plafond dépassé")
    @ApiResponse(responseCode = "404", description = "Remboursement ou crédit spot introuvable")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RemboursementCreditSpotResponseDto> modifier(@PathVariable Long id,
                                                                   @Valid @RequestBody RemboursementCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.modifier(id, dto));
    }

    @Operation(summary = "Supprimer un remboursement de crédit spot", description = "Réservé SYSTEM_ADMIN ; PREVU et sans transaction liée.")
    @ApiResponse(responseCode = "204", description = "Remboursement supprimé", content = @Content)
    @ApiResponse(responseCode = "400", description = "Remboursement payé, transaction liée ou plafond dépassé par le retrait")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les remboursements en PDF", description = "Mêmes critères que /search, sans pagination.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(RemboursementCreditSpotSearchDto criteres,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.PDF, service.exporter(criteres, FormatExport.PDF, colonnes), "remboursements_credit_spot");
    }

    @Operation(summary = "Exporter les remboursements en Excel", description = "Mêmes critères et même paramètre `colonnes` que le PDF.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = EXCEL))
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(RemboursementCreditSpotSearchDto criteres,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.EXCEL, service.exporter(criteres, FormatExport.EXCEL, colonnes), "remboursements_credit_spot");
    }
}
