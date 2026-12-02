package staport.finance.gBanque.commision.controller;

import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.FormatExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.commision.dtos.*;
import staport.finance.gBanque.commision.service.ICommissionService;

import java.time.LocalDate;

/**
 * Autorisations (cf. {@code docs/rbac/commission.md}) : réservé Finance/SYSTEM_ADMIN sur toutes
 * les actions (donnée financière propre au département Finance, mirroring
 * {@code CautionController}/{@code ImpotEtTaxeController}), suppression et changement de statut
 * (PREVU/PAYE) réservés SYSTEM_ADMIN.
 */
@Tag(name = "Commissions", description = "Gestion des commissions bancaires générées manuellement ou automatiquement")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/commissions")
public class CommissionController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LogManager.getLogger(CommissionController.class);
    private final ICommissionService commissionService;

    public CommissionController(ICommissionService commissionService) {
        this.commissionService = commissionService;
    }

    // --- Create ---
    @Operation(summary = "Créer une commission")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CommissionResponseDto> createCommission(
            @Validated @RequestBody CommissionRequestDto requestDto) {
        log.info("REST request to create commission: {}", requestDto);
        CommissionResponseDto responseDto = commissionService.createCommission(requestDto);
        return ResponseEntity.ok(responseDto);
    }

    // --- Get by ID ---
    @Operation(summary = "Récupérer une commission par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CommissionResponseDto> getById(@PathVariable Long id) {
        log.info("REST request to get commission with id={}", id);
        CommissionResponseDto responseDto = commissionService.getById(id);
        return ResponseEntity.ok(responseDto);
    }

    // --- Search with pagination + aggregate total ---
    @Operation(summary = "Recherche paginée des commissions")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<EncoursCommissionDto> searchCommissions(
            @RequestBody CommissionSearchDto searchDto,
            Pageable pageable) {
        log.info("REST request to search commissions with criteria: {}", searchDto);
        return ResponseEntity.ok(commissionService.searchCommissions(searchDto, pageable));
    }

    // --- Update ---
    @Operation(summary = "Modifier une commission")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CommissionResponseDto> updateCommission(
            @PathVariable Long id,
            @Validated @RequestBody CommissionRequestDto requestDto) {
        log.info("REST request to update commission id={}", id);
        CommissionResponseDto responseDto = commissionService.updateCommission(id, requestDto);
        return ResponseEntity.ok(responseDto);
    }

    // --- Delete ---
    @Operation(summary = "Supprimer une commission", description = "Réservé SYSTEM_ADMIN. Refusé si la commission n'est plus au statut PREVU.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteCommission(@PathVariable Long id) {
        log.info("REST request to delete commission id={}", id);
        commissionService.deleteCommission(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Exporter les commissions en PDF",
            description = "Mêmes critères que la liste, sans pagination. Paramètre `colonnes` répétable : colonnes à "
                    + "inclure, dans l'ordre de la liste ; absent ou sans clé reconnue : toutes.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute CommissionSearchDto searchDto,
                                              @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les commissions en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute CommissionSearchDto searchDto,
                                                @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(CommissionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, commissionService.exporter(searchDto, format, colonnes), "commissions");
    }

    // --- Fusion ---
    /**
     * Fusionne plusieurs commissions sur cautions en une seule.
     * Contraintes : même banque, même dateEmission, status=PREVU, operation=CAUTION.
     */
    @Operation(summary = "Fusionner plusieurs commissions sur cautions",
            description = "Contraintes : même banque, même dateEmission, status=PREVU, operation=CAUTION.")
    @PostMapping("/fusionner")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<CommissionFusionResponse> fusionner(
            @Validated @RequestBody CommissionFusionRequest request) {
        log.info("REST request to fusionner {} commissions, libellé='{}'",
                request.getIds().size(), request.getLibelle());
        CommissionFusionResponse response = commissionService.fusionner(request);
        return ResponseEntity.ok(response);
    }

}
