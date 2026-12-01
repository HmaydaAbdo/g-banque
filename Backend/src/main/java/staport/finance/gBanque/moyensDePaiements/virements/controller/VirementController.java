package staport.finance.gBanque.moyensDePaiements.virements.controller;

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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.virements.dtos.*;
import staport.finance.gBanque.moyensDePaiements.virements.service.VirementService;


@Tag(name = "Virements", description = "Gestion des virements nationaux — encaissements et décaissements")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/virements")
@PreAuthorize(VirementController.FINANCE_OR_ADMIN)
public class VirementController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final VirementService virementService;

    public VirementController(VirementService virementService) {
        this.virementService = virementService;
    }

    @Operation(summary = "Créer un virement d'encaissement")
    @PostMapping
    public ResponseEntity<VirementResponseDto> createVirement(@Valid @RequestBody VirementRequestDto dto) {
        VirementResponseDto response = virementService.createEncaissementVirement(dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Modifier un virement d'encaissement")
    @PutMapping("/{id}")
    public ResponseEntity<VirementResponseDto> updateVirement(@PathVariable Long id, @Valid @RequestBody VirementRequestDto dto) {
        VirementResponseDto response = virementService.editEncaissementVirement(id, dto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Consulter un virement par ID")
    @GetMapping("/{id}")
    public ResponseEntity<VirementResponseDto> getVirementByid(@PathVariable Long id) {
        VirementResponseDto response = virementService.getVirementById(id);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Supprimer un virement")
    @PreAuthorize(SYSTEM_ADMIN)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVirement(@PathVariable Long id) {
        virementService.deleteVirement(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lister les virements d'encaissement")
    @GetMapping("/encaissements")
    public ResponseEntity<Page<VirementResponseDto>> getEncaissementVirements(VirementSearchDto searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        Page<VirementResponseDto> result = virementService.getEncaissementVirements(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Lister les virements de décaissement")
    @GetMapping("/decaissements")
    public ResponseEntity<Page<VirementResponseDto>> getDecaissementVirements(VirementSearchDto searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        Page<VirementResponseDto> result = virementService.getDecaissementVirements(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : numero, dateEmission, dateOperation, dateValeur, emetteur, beneficiaire, banqueEmettrice, banqueBeneficiaire, ribBeneficiaire, montant, libelle, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les virements d'encaissement en PDF",
            description = "Mêmes critères que GET /virements/encaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/encaissements/export/pdf")
    public ResponseEntity<byte[]> exportEncaissementsPdf(VirementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les virements d'encaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /encaissements/export/pdf.")
    @GetMapping("/encaissements/export/excel")
    public ResponseEntity<byte[]> exportEncaissementsExcel(VirementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    @Operation(summary = "Exporter les virements de décaissement en PDF",
            description = "Mêmes critères que GET /virements/decaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/decaissements/export/pdf")
    public ResponseEntity<byte[]> exportDecaissementsPdf(VirementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les virements de décaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /decaissements/export/pdf.")
    @GetMapping("/decaissements/export/excel")
    public ResponseEntity<byte[]> exportDecaissementsExcel(VirementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportEncaissements(VirementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, virementService.exportEncaissements(searchDto, format, colonnes), "virements_encaissements");
    }

    private ResponseEntity<byte[]> exportDecaissements(VirementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, virementService.exportDecaissements(searchDto, format, colonnes), "virements_decaissements");
    }
}
