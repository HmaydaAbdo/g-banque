package staport.finance.gBanque.creditspot.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.format.annotation.DateTimeFormat;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotEncoursResponseDto;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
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

    private final ICreditSpotService service;

    public CreditSpotController(ICreditSpotService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un crédit spot")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> creer(@Valid @RequestBody CreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.creer(dto));
    }

    @Operation(summary = "Récupérer un crédit spot")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Recherche paginée des crédits spot",
            description = "Filtres : banque, statut. Avec statut ACTIF, c'est la liste de choix des formulaires. "
                    + "Encours et disponible à la date de consultation.")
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
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> modifier(@PathVariable Long id, @Valid @RequestBody CreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.modifier(id, dto));
    }

    @Operation(summary = "Archiver un crédit spot", description = "Définitif : un crédit archivé ne se réactive pas.")
    @PatchMapping("/{id}/archiver")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CreditSpotResponseDto> archiver(@PathVariable Long id) {
        return ResponseEntity.ok(service.archiver(id));
    }

    @Operation(summary = "Supprimer un crédit spot", description = "Réservé SYSTEM_ADMIN.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les crédits spot en PDF", description = "Mêmes critères que /search, sans pagination.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(
            CreditSpotSearchDto criteres,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"credits_spot_" + LocalDate.now() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(service.exporterPdf(criteres, dateReference, payeSeulement));
    }

    @Operation(summary = "Exporter les crédits spot en Excel", description = "Mêmes critères et mêmes colonnes que le PDF.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(
            CreditSpotSearchDto criteres,
            @Parameter(description = DATE_REFERENCE)
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateReference,
            @Parameter(description = PAYE_SEULEMENT) @RequestParam(defaultValue = "false") boolean payeSeulement) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"credits_spot_" + LocalDate.now() + ".xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(service.exporterExcel(criteres, dateReference, payeSeulement));
    }
}
