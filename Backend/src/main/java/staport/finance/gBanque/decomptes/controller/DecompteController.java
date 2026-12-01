package staport.finance.gBanque.decomptes.controller;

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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import staport.finance.gBanque.decomptes.dtos.request.DecompteRequestDto;
import staport.finance.gBanque.decomptes.dtos.request.DecompteSearchDto;
import staport.finance.gBanque.decomptes.dtos.response.DecompteResponseDto;
import staport.finance.gBanque.decomptes.service.IDecompteService;

/**
 * REST controller for managing décomptes records.
 * Provides a complete CRUD and search API.
 *
 * <p>Injecte {@link IDecompteService} (DIP — jamais la classe concrète).
 *
 * <p>Autorisations (cf. {@code docs/rbac/decomptes.md}) : réservé Finance/SYSTEM_ADMIN sur
 * toutes les actions (donnée financière propre au département Finance, mirroring
 * {@code CautionController}), suppression et changement de statut (PREVU/PAYE) réservés
 * SYSTEM_ADMIN.
 */
@Tag(name = "Décomptes", description = "Gestion des décomptes de travaux rattachés aux marchés")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/decomptes")
public class DecompteController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IDecompteService decompteService;

    public DecompteController(IDecompteService decompteService) {
        this.decompteService = decompteService;
    }

    @Operation(summary = "Créer un décompte")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DecompteResponseDto> createDecompte(@Valid @RequestBody DecompteRequestDto requestDTO) {
        DecompteResponseDto responseDTO = decompteService.createDecompte(requestDTO);
        return new ResponseEntity<>(responseDTO, HttpStatus.CREATED);
    }

    @Operation(summary = "Modifier un décompte")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DecompteResponseDto> updateDecompte(@PathVariable Long id, @Valid @RequestBody DecompteRequestDto requestDTO) {
        DecompteResponseDto responseDTO = decompteService.updateDecompte(id, requestDTO);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Supprimer un décompte", description = "Réservé SYSTEM_ADMIN.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteDecompte(@PathVariable Long id) {
        decompteService.deleteDecompte(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Récupérer un décompte par ID")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DecompteResponseDto> getDecompteById(@PathVariable Long id) {
        DecompteResponseDto responseDTO = decompteService.findById(id);
        return ResponseEntity.ok(responseDTO);
    }

    @Operation(summary = "Recherche paginée des décomptes")
    @GetMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<DecompteResponseDto>> searchDecomptes(@ModelAttribute DecompteSearchDto searchDTO, @PageableDefault Pageable pageable) {
        Page<DecompteResponseDto> page = decompteService.findAll(searchDTO, pageable);
        return ResponseEntity.ok(page);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : id, marche, banque, montant, observation,"
            + " dateEmission, dateOperation, dateValeur, statut — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les décomptes en PDF",
            description = "Mêmes critères que GET /decomptes — sans pagination." + COLONNES_DOC)
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@ModelAttribute DecompteSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les décomptes en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@ModelAttribute DecompteSearchDto searchDTO,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDTO, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(DecompteSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, decompteService.exporter(searchDTO, format, colonnes), "decomptes");
    }

}
