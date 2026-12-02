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
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.services.IDeblocageCreditSpotService;

/**
 * Autorisations (cf. {@code docs/rbac/README.md}, chapitre Crédit spot) : Finance ou administrateur pour créer, lire,
 * modifier et exporter ; suppression et retour à « prévu » réservés à l'administrateur système.
 */
@Tag(name = "Déblocages de crédit spot", description = "Encaissements tirés sur un crédit spot")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/deblocages-credit-spot")
public class DeblocageCreditSpotController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";
    private static final String INTROUVABLE = "Déblocage introuvable";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String COLONNES = "Colonnes à inclure, dans l'ordre de la liste (paramètre répétable) ; absent ou sans clé reconnue : toutes.";

    private final IDeblocageCreditSpotService service;

    public DeblocageCreditSpotController(IDeblocageCreditSpotService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un déblocage de crédit spot", description = "Toujours créé au statut PREVU.")
    @ApiResponse(responseCode = "400", description = "Crédit archivé, dates hors période ou plafond dépassé")
    @ApiResponse(responseCode = "404", description = "Crédit spot introuvable")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> creer(@Valid @RequestBody DeblocageCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.creer(dto));
    }

    @Operation(summary = "Récupérer un déblocage de crédit spot")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Recherche paginée des déblocages de crédit spot", description = "Filtres sur tous les champs de la liste.")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<DeblocageCreditSpotResponseDto>> rechercher(@RequestBody DeblocageCreditSpotSearchDto criteres,
                                                                           Pageable pageable) {
        return ResponseEntity.ok(service.rechercher(criteres, pageable));
    }

    @Operation(summary = "Modifier un déblocage de crédit spot", description = "Réservé à un déblocage PREVU ; le crédit peut changer.")
    @ApiResponse(responseCode = "400",
            description = "Déblocage payé, crédit archivé, dates hors période, plafond dépassé ou remboursements plus couverts")
    @ApiResponse(responseCode = "404", description = "Déblocage ou crédit spot introuvable")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> modifier(@PathVariable Long id,
                                                                   @Valid @RequestBody DeblocageCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.modifier(id, dto));
    }

    @Operation(summary = "Supprimer un déblocage de crédit spot", description = "Réservé SYSTEM_ADMIN ; PREVU et sans transaction liée.")
    @ApiResponse(responseCode = "204", description = "Déblocage supprimé", content = @Content)
    @ApiResponse(responseCode = "400", description = "Déblocage payé, transaction liée ou remboursements plus couverts")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les déblocages en PDF", description = "Mêmes critères que /search, sans pagination.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(DeblocageCreditSpotSearchDto criteres,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.PDF, service.exporter(criteres, FormatExport.PDF, colonnes), "deblocages_credit_spot");
    }

    @Operation(summary = "Exporter les déblocages en Excel", description = "Mêmes critères et même paramètre `colonnes` que le PDF.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = EXCEL))
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(DeblocageCreditSpotSearchDto criteres,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.EXCEL, service.exporter(criteres, FormatExport.EXCEL, colonnes), "deblocages_credit_spot");
    }
}
