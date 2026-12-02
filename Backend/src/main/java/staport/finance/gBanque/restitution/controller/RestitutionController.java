package staport.finance.gBanque.restitution.controller;

import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.FormatExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.restitution.dtos.RestitutionRequestDto;
import staport.finance.gBanque.restitution.dtos.RestitutionResponseDto;
import staport.finance.gBanque.restitution.dtos.RestitutionSearchDto;
import staport.finance.gBanque.restitution.service.IRestitutionService;

/**
 * Injecte {@link IRestitutionService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/restitution.md}) : réservé Finance/SYSTEM_ADMIN sur toutes
 * les actions (donnée financière propre au département Finance, mirroring
 * {@code ImpayeeController}/{@code ImpotEtTaxeController}), suppression et changement de statut
 * (PREVU/PAYE) réservés SYSTEM_ADMIN.
 */
@Tag(name = "Restitutions", description = "Gestion des restitutions rattachées aux banques")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/restitutions")
public class RestitutionController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LogManager.getLogger(RestitutionController.class);
    private final IRestitutionService restitutionService;

    public RestitutionController(IRestitutionService restitutionService) {
        this.restitutionService = restitutionService;
    }

    // --- Create ---
    @Operation(summary = "Créer une restitution")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RestitutionResponseDto> createRestitution(@Validated @RequestBody RestitutionRequestDto requestDto) {
        log.info("Requête REST pour créer une restitution: {}", requestDto);
        RestitutionResponseDto responseDto = restitutionService.createRestitution(requestDto);
        log.info("Restitution créée avec succès: id={}", responseDto.id());
        return ResponseEntity.ok(responseDto);
    }

    // --- Get by ID ---
    @Operation(summary = "Récupérer une restitution par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RestitutionResponseDto> getById(@PathVariable Long id) {
        log.info("Requête REST pour récupérer la restitution avec l'id={}", id);
        RestitutionResponseDto responseDto = restitutionService.getById(id);
        log.info("Restitution récupérée avec succès: id={}", id);
        return ResponseEntity.ok(responseDto);
    }

    // --- Search with pagination ---
    @Operation(summary = "Recherche paginée des restitutions")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<RestitutionResponseDto>> searchRestitutions(
            @RequestBody RestitutionSearchDto searchDto,
            Pageable pageable) {
        log.info("Requête REST pour rechercher des restitutions avec les critères: {}", searchDto);
        Page<RestitutionResponseDto> page = restitutionService.searchRestitutions(searchDto, pageable);
        log.info("Recherche terminée: {} restitutions trouvées sur {} page(s)",
                page.getTotalElements(), page.getTotalPages());
        return ResponseEntity.ok(page);
    }

    // --- Update ---
    @Operation(summary = "Modifier une restitution")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<RestitutionResponseDto> updateRestitution(
            @PathVariable Long id,
            @Validated @RequestBody RestitutionRequestDto requestDto) {
        log.info("Requête REST pour mettre à jour la restitution id={} avec les données: {}", id, requestDto);
        RestitutionResponseDto responseDto = restitutionService.updateRestitution(id, requestDto);
        log.info("Restitution mise à jour avec succès: id={}", id);
        return ResponseEntity.ok(responseDto);
    }

    // --- Delete ---
    @Operation(summary = "Supprimer une restitution", description = "Réservé SYSTEM_ADMIN. Refusé si la restitution n'est plus au statut PREVU.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteRestitution(@PathVariable Long id) {
        log.info("Requête REST pour supprimer la restitution id={}", id);
        restitutionService.deleteRestitution(id);
        log.info("Restitution supprimée avec succès: id={}", id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les restitutions en PDF",
            description = "Mêmes critères que la liste, sans pagination. Paramètre `colonnes` répétable : colonnes à "
                    + "inclure, dans l'ordre de la liste ; absent ou sans clé reconnue : toutes.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute RestitutionSearchDto searchDto,
                                              @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les restitutions en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute RestitutionSearchDto searchDto,
                                                @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(RestitutionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, restitutionService.exporter(searchDto, format, colonnes), "restitutions");
    }

}
