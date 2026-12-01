package staport.finance.gBanque.droitConstate.controller;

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
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateRequestDto;
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateSearchDto;
import staport.finance.gBanque.droitConstate.dtos.response.DroitConstateResponseDto;
import staport.finance.gBanque.droitConstate.service.IDroitConstateService;

import java.time.LocalDate;

/**
 * REST controller for managing Droit Constaté records.
 * Provides a complete CRUD and search API.
 *
 * <p>Injecte {@link IDroitConstateService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/droits-constate.md}) : réservé Finance/SYSTEM_ADMIN sur
 * toutes les actions (donnée financière propre au département Finance, mirroring
 * {@code CautionController}), suppression et changement de statut (PREVU/PAYE) réservés
 * SYSTEM_ADMIN.
 */
@Tag(name = "Droits Constatés", description = "Gestion des droits constatés (déblocages/remboursements) rattachés aux marchés")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/droitsConstate")
public class DroitConstateController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IDroitConstateService droitConstateService;

    public DroitConstateController(IDroitConstateService droitConstateService) {
        this.droitConstateService = droitConstateService;
    }

    @Operation(summary = "Créer un droit constaté")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DroitConstateResponseDto> createDroitConstate(@Valid @RequestBody DroitConstateRequestDto requestDTO) throws Exception {
        DroitConstateResponseDto responseDTO = droitConstateService.createDroitConstate(requestDTO);
        return new ResponseEntity<>(responseDTO, HttpStatus.CREATED);
    }

    @Operation(summary = "Modifier un droit constaté")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DroitConstateResponseDto> updateDroitConstate(@PathVariable Long id, @Valid @RequestBody DroitConstateRequestDto requestDTO) throws Exception {
        DroitConstateResponseDto responseDTO = droitConstateService.updateDroitConstate(id, requestDTO);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Supprimer un droit constaté", description = "Réservé SYSTEM_ADMIN.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteDroitConstate(@PathVariable Long id) {
        droitConstateService.deleteDroitConstate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Récupérer un droit constaté par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DroitConstateResponseDto> getDroitConstateById(@PathVariable Long id) {
        DroitConstateResponseDto responseDTO = droitConstateService.findById(id);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Recherche paginée des droits constatés")
    @GetMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<DroitConstateResponseDto>> searchDroitConstates(@ModelAttribute DroitConstateSearchDto searchDTO, @PageableDefault Pageable pageable) {
        Page<DroitConstateResponseDto> page = droitConstateService.findAll(searchDTO, pageable);
        return ResponseEntity.ok(page);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : id, marche, banque, montant, observation,"
            + " dateEmission, dateOperation, dateValeur, type, statut — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les droits constatés en PDF",
            description = "Mêmes critères que GET /droitsConstate — sans pagination." + COLONNES_DOC)
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute DroitConstateSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les droits constatés en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute DroitConstateSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(DroitConstateSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, droitConstateService.exporter(searchDTO, format, colonnes), "droits_constates");
    }

    @Operation(summary = "Exporter tous les droits constatés par marché")
    @GetMapping("/export/pdf/global")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exportGlobalPdf() {
        return pdfResponse(droitConstateService.exportGlobalPdf(), "droits_constates_global");
    }

    private ResponseEntity<byte[]> pdfResponse(byte[] pdf, String filenamePrefix) {
        String filename = filenamePrefix + "_" + LocalDate.now() + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
