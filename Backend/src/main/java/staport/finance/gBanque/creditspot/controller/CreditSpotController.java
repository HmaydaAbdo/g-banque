package staport.finance.gBanque.creditspot.controller;

import java.util.List;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.FormatExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotEncoursResponseDto;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.services.ICreditSpotService;

import java.time.LocalDate;

/**
 * Autorisations (cf. {@code docs/rbac/README.md}, chapitre Crédit spot) : Finance ou administrateur sur toutes les
 * actions, sauf la suppression réservée à l'administrateur système.
 */
@Tag(name = "Crédit spot", description = "Lignes de crédit à court terme : plafond, taux annuel et période de validité")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/credits-spot")
public class CreditSpotController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";
    private static final String DATE_REFERENCE =
            "Date de consultation de l'encours et du disponible — aujourd'hui par défaut, pas de date future";
    private static final String PAYE_SEULEMENT =
            "Vrai : seuls les mouvements payés comptent ; faux (défaut) : vue prévisionnelle, payés + prévus";
    private static final String DATE_HORS_LIMITES = "Date de consultation future ou antérieure à la date minimale";
    private static final String INTROUVABLE = "Crédit spot introuvable";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String COLONNES = "Colonnes à inclure, dans l'ordre de la liste (paramètre répétable) ; absent ou sans clé reconnue : toutes.";

    private final ICreditSpotService service;

    public CreditSpotController(ICreditSpotService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un crédit spot")
    @ApiResponse(responseCode = "400", description = "Champ invalide ou date de fin avant la date de début")
    @ApiResponse(responseCode = "404", description = "Banque introuvable")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> creer(@Valid @RequestBody CreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.creer(dto));
    }

    @Operation(summary = "Récupérer un crédit spot")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Recherche paginée des crédits spot",
            description = "Filtres : banque, statut. Avec statut ACTIF, c'est la liste de choix des formulaires. "
                    + "Encours et disponible à la date de consultation.")
    @ApiResponse(responseCode = "400", description = DATE_HORS_LIMITES)
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<CreditSpotResponseDto>> rechercher(
            @RequestBody CreditSpotSearchDto criteres, Pageable pageable,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement) {
        return ResponseEntity.ok(service.rechercher(criteres, pageable, dateReference, payeSeulement));
    }

    @Operation(summary = "Détail de l'encours d'un crédit spot",
            description = "Le crédit, puis les déblocages et remboursements comptés dans son encours à la date de consultation.")
    @ApiResponse(responseCode = "400", description = DATE_HORS_LIMITES)
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @GetMapping("/{id}/encours")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotEncoursResponseDto> encours(
            @PathVariable Long id,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement) {
        return ResponseEntity.ok(service.encours(id, dateReference, payeSeulement));
    }

    @Operation(summary = "Modifier un crédit spot", description = "Refusé si le crédit est archivé.")
    @ApiResponse(responseCode = "400",
            description = "Crédit archivé, banque changée malgré des mouvements, plafond sous l'encours prévisionnel le plus haut ou période trop courte")
    @ApiResponse(responseCode = "404", description = "Crédit spot ou banque introuvable")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> modifier(@PathVariable Long id, @Valid @RequestBody CreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.modifier(id, dto));
    }

    @Operation(summary = "Archiver un crédit spot", description = "Définitif : un crédit archivé ne se réactive pas.")
    @ApiResponse(responseCode = "400", description = "Crédit déjà archivé ou déblocage / remboursement encore prévu")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @PatchMapping("/{id}/archiver")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> archiver(@PathVariable Long id) {
        return ResponseEntity.ok(service.archiver(id));
    }

    @Operation(summary = "Supprimer un crédit spot", description = "Réservé SYSTEM_ADMIN.")
    @ApiResponse(responseCode = "204", description = "Crédit supprimé", content = @Content)
    @ApiResponse(responseCode = "400", description = "Des déblocages ou remboursements sont rattachés au crédit")
    @ApiResponse(responseCode = "404", description = INTROUVABLE)
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les crédits spot en PDF", description = "Mêmes critères que /search, sans pagination.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @ApiResponse(responseCode = "400", description = DATE_HORS_LIMITES)
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(
            CreditSpotSearchDto criteres,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.PDF,
                service.exporter(criteres, dateReference, payeSeulement, FormatExport.PDF, colonnes), "credits_spot");
    }

    @Operation(summary = "Exporter les crédits spot en Excel", description = "Mêmes critères et même paramètre `colonnes` que le PDF.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = EXCEL))
    @ApiResponse(responseCode = "400", description = DATE_HORS_LIMITES)
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(
            CreditSpotSearchDto criteres,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.EXCEL,
                service.exporter(criteres, dateReference, payeSeulement, FormatExport.EXCEL, colonnes), "credits_spot");
    }
}
