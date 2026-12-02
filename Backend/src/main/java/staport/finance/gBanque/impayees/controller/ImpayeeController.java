package staport.finance.gBanque.impayees.controller;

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
import staport.finance.gBanque.impayees.dtos.*;
import staport.finance.gBanque.impayees.service.IImpayeeService;

/**
 * Injecte {@link IImpayeeService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/impayees.md}) : réservé Finance/SYSTEM_ADMIN sur toutes
 * les actions (donnée financière propre au département Finance, mirroring
 * {@code ImpotEtTaxeController}/{@code CommissionController}), suppression et changement de statut
 * (PREVU/PAYE) réservés SYSTEM_ADMIN.
 */
@Tag(name = "Impayées", description = "Gestion des chèques/effets impayés rattachés aux banques")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/impayees")
public class ImpayeeController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LogManager.getLogger(ImpayeeController.class);
    private final IImpayeeService impayeeService;

    public ImpayeeController(IImpayeeService impayeeService) {
        this.impayeeService = impayeeService;
    }

    @Operation(summary = "Créer une impayée")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpayeeResponseDto> createImpayee(@Validated @RequestBody ImpayeeRequestDto requestDto) {
        log.info("Requête REST: Création d'une impayée: {}", requestDto);
        return ResponseEntity.ok(impayeeService.createImpayee(requestDto));
    }

    @Operation(summary = "Récupérer une impayée par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpayeeResponseDto> getById(@PathVariable Long id) {
        log.info("Requête REST: Récupération impayée id={}", id);
        return ResponseEntity.ok(impayeeService.getById(id));
    }

    @Operation(summary = "Recherche paginée des impayées")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<ImpayeeResponseDto>> searchImpayees(@RequestBody ImpayeeSearchDto searchDto, Pageable pageable) {
        log.info("Requête REST: Recherche impayées - Critères: {}", searchDto);
        return ResponseEntity.ok(impayeeService.searchImpayees(searchDto, pageable));
    }

    @Operation(summary = "Modifier une impayée")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpayeeResponseDto> updateImpayee(@PathVariable Long id, @Validated @RequestBody ImpayeeRequestDto requestDto) {
        log.info("Requête REST: Mise à jour impayée id={}", id);
        return ResponseEntity.ok(impayeeService.updateImpayee(id, requestDto));
    }

    @Operation(summary = "Supprimer une impayée", description = "Réservé SYSTEM_ADMIN. Refusé si l'impayée n'est plus au statut PREVU.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteImpayee(@PathVariable Long id) {
        log.info("Requête REST: Suppression impayée id={}", id);
        impayeeService.deleteImpayee(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les impayées en PDF",
            description = "Mêmes critères que la liste, sans pagination. Paramètre `colonnes` répétable : colonnes à "
                    + "inclure, dans l'ordre de la liste ; absent ou sans clé reconnue : toutes.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute ImpayeeSearchDto searchDto,
                                              @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les impayées en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute ImpayeeSearchDto searchDto,
                                                @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(ImpayeeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, impayeeService.exporter(searchDto, format, colonnes), "impayees");
    }

}
