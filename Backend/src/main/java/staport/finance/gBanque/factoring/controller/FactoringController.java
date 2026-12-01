package staport.finance.gBanque.factoring.controller;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.factoring.dtos.request.FactoringRequestDto;
import staport.finance.gBanque.factoring.dtos.request.FactoringSearchDto;
import staport.finance.gBanque.factoring.dtos.response.FactoringResponseDto;
import staport.finance.gBanque.factoring.service.IFactoringService;

import java.time.LocalDate;

/**
 * REST controller for managing Factoring records.
 * Provides a complete CRUD and search API.
 *
 * <p>Injecte {@link IFactoringService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/factoring.md}) : réservé Finance/SYSTEM_ADMIN sur toutes
 * les actions (donnée financière propre au département Finance, mirroring
 * {@code CautionController}), suppression et changement de statut (PREVU/PAYE) réservés
 * SYSTEM_ADMIN.
 */
@Tag(name = "Factoring", description = "Gestion des factorings (déblocages/remboursements) rattachés aux marchés")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/factoring")
public class FactoringController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IFactoringService factoringService;

    public FactoringController(IFactoringService factoringService) {
        this.factoringService = factoringService;
    }

    @Operation(summary = "Créer un factoring")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<FactoringResponseDto> createFactoring(@Valid @RequestBody FactoringRequestDto requestDTO) throws Exception {
        FactoringResponseDto responseDTO = factoringService.createFactoring(requestDTO);
        return new ResponseEntity<>(responseDTO, HttpStatus.CREATED);
    }

    @Operation(summary = "Modifier un factoring")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<FactoringResponseDto> updateFactoring(@PathVariable Long id, @Valid @RequestBody FactoringRequestDto requestDTO) throws Exception {
        FactoringResponseDto responseDTO = factoringService.updateFactoring(id, requestDTO);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Supprimer un factoring", description = "Réservé SYSTEM_ADMIN.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteFactoring(@PathVariable Long id) {
        factoringService.deleteFactoring(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Récupérer un factoring par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<FactoringResponseDto> getFactoringById(@PathVariable Long id) {
        FactoringResponseDto responseDTO = factoringService.findById(id);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Recherche paginée des factorings")
    @GetMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<FactoringResponseDto>> searchFactoring(@ModelAttribute FactoringSearchDto searchDTO, @PageableDefault Pageable pageable) {
        Page<FactoringResponseDto> page = factoringService.findAll(searchDTO, pageable);
        return ResponseEntity.ok(page);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : id, marche, banque, montant, observation,"
            + " dateEmission, dateOperation, dateValeur, type, statut — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les factorings en PDF",
            description = "Mêmes critères que GET /factoring — sans pagination." + COLONNES_DOC)
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute FactoringSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les factorings en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute FactoringSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(FactoringSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, factoringService.exporter(searchDTO, format, colonnes), "factoring");
    }

    @Operation(summary = "Exporter tous les factorings par marché")
    @GetMapping("/export/pdf/global")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exportGlobalPdf() {
        return pdfResponse(factoringService.exportGlobalPdf(), "factoring_global");
    }

    private ResponseEntity<byte[]> pdfResponse(byte[] pdf, String filenamePrefix) {
        String filename = filenamePrefix + "_" + LocalDate.now() + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
