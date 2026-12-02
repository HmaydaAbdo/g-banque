package staport.finance.gBanque.impot_taxes.controller;

import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.FormatExport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.impot_taxes.dtos.request.ImpotEtTaxeFusionRequest;
import staport.finance.gBanque.impot_taxes.dtos.request.ImpotEtTaxeRequestDto;
import staport.finance.gBanque.impot_taxes.dtos.request.ImpotEtTaxeSearchDto;
import staport.finance.gBanque.impot_taxes.dtos.response.EncoursImpotEtTaxeDto;
import staport.finance.gBanque.impot_taxes.dtos.response.ImpotEtTaxeResponseDto;
import staport.finance.gBanque.impot_taxes.service.IImpotEtTaxeService;

/**
 * Injecte {@link IImpotEtTaxeService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/impots-taxes.md}) : réservé Finance/SYSTEM_ADMIN sur
 * toutes les actions (donnée financière propre au département Finance, mirroring
 * {@code CautionController}/{@code DecompteController}), suppression et changement de statut
 * (PREVU/PAYE) réservés SYSTEM_ADMIN.
 */
@Tag(name = "Impôts et Taxes", description = "Gestion des impôts et taxes (TVA, IR, IS, pénalités...) rattachés aux banques")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/impots-taxes")
public class ImpotEtTaxeController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IImpotEtTaxeService impotEtTaxeService;

    public ImpotEtTaxeController(IImpotEtTaxeService impotEtTaxeService) {
        this.impotEtTaxeService = impotEtTaxeService;
    }

    @Operation(summary = "Créer un impôt/taxe")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpotEtTaxeResponseDto> createImpotEtTaxe(@Valid @RequestBody ImpotEtTaxeRequestDto requestDto) {
        return ResponseEntity.ok(impotEtTaxeService.createImpotEtTaxe(requestDto));
    }

    @Operation(summary = "Récupérer un impôt/taxe par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpotEtTaxeResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(impotEtTaxeService.getById(id));
    }

    @Operation(summary = "Recherche paginée des impôts/taxes")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<EncoursImpotEtTaxeDto> searchImpotEtTaxes(@RequestBody ImpotEtTaxeSearchDto searchDto, Pageable pageable) {
        return ResponseEntity.ok(impotEtTaxeService.searchImpotEtTaxes(searchDto, pageable));
    }

    /** Réutilisé par l'écran « TVA sur cautions » (filtre {@code motif=TVA_COMMISSION_CAUTION}). */
    @Operation(summary = "Exporter les impôts et taxes en PDF",
            description = "Mêmes critères que la liste, sans pagination. Paramètre `colonnes` répétable : colonnes à "
                    + "inclure, dans l'ordre de la liste ; absent ou sans clé reconnue : toutes.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute ImpotEtTaxeSearchDto searchDto,
                                              @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les impôts et taxes en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute ImpotEtTaxeSearchDto searchDto,
                                                @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(ImpotEtTaxeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, impotEtTaxeService.exporter(searchDto, format, colonnes), "impots_taxes");
    }

    @Operation(summary = "Modifier un impôt/taxe")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpotEtTaxeResponseDto> updateImpotEtTaxe(@PathVariable Long id, @Valid @RequestBody ImpotEtTaxeRequestDto requestDto) {
        return ResponseEntity.ok(impotEtTaxeService.updateImpotEtTaxe(id, requestDto));
    }

    @Operation(summary = "Supprimer un impôt/taxe", description = "Réservé SYSTEM_ADMIN.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteImpotEtTaxe(@PathVariable Long id) {
        impotEtTaxeService.deleteImpotEtTaxe(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Fusionner plusieurs TVA en une seule",
            description = "Contraintes : même banque, même dateEmission, même motif, status=PREVU.")
    @PostMapping("/fusionner")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<ImpotEtTaxeResponseDto> fusionner(@Valid @RequestBody ImpotEtTaxeFusionRequest request) {
        return ResponseEntity.ok(impotEtTaxeService.fusionner(request));
    }
}
