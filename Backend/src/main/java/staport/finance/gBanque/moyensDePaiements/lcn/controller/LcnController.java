package staport.finance.gBanque.moyensDePaiements.lcn.controller;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.lcn.dtos.*;
import staport.finance.gBanque.moyensDePaiements.lcn.services.LcnService;


@Tag(name = "LCN", description = "Gestion des LCN (lettres de change normalisées) — encaissements et décaissements")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/lcns")
@PreAuthorize(LcnController.FINANCE_OR_ADMIN)
public class LcnController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final LcnService lcnService;

    public LcnController(LcnService lcnService) {
        this.lcnService = lcnService;
    }

    @Operation(summary = "Créer un LCN d'encaissement")
    @PostMapping()
    public ResponseEntity<LcnResponseDTO> createLcn(@RequestBody LcnRequestDto requestDto) {
        LcnResponseDTO createdLcn = lcnService.createLcn(requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdLcn);
    }

    @Operation(summary = "Modifier un LCN d'encaissement")
    @PutMapping("/{id}")
    public ResponseEntity<LcnResponseDTO> updateLcn(@PathVariable Long id, @RequestBody LcnRequestDto requestDto) {
        LcnResponseDTO response = lcnService.editEncaissementLcn(id, requestDto);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Consulter un LCN par ID")
    @GetMapping("/{id}")
    public ResponseEntity<LcnResponseDTO> getLcnById(@PathVariable Long id) {
        LcnResponseDTO response = lcnService.getLcnById(id);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Supprimer un LCN")
    @PreAuthorize(SYSTEM_ADMIN)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLcn(@PathVariable Long id) {
        lcnService.deleteLcn(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lister les LCN de décaissement")
    @GetMapping("/decaissements")
    public ResponseEntity<Page<LcnResponseDTO>> getAllDecaissements(LcnSearchDTO searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        Page<LcnResponseDTO> result = lcnService.getDecaissements(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Lister les LCN d'encaissement (hors escompte)")
    @GetMapping("/encaissements")
    public ResponseEntity<Page<LcnResponseDTO>> getAllEncaissements(LcnSearchDTO searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        Page<LcnResponseDTO> result = lcnService.getEncaissements(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Lister les LCN d'escompte")
    @GetMapping("/escomptes")
    public ResponseEntity<Page<LcnResponseDTO>> getAllEscomptes(LcnSearchDTO searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        Page<LcnResponseDTO> result = lcnService.getEscomptes(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : numero, dateEmission, dateEcheance, dateOperation, dateValeur, montant, emetteur, beneficiaire, banque, nature, libelle, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les LCN d'encaissement en PDF",
            description = "Mêmes critères que GET /lcns/encaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/encaissements/export/pdf")
    public ResponseEntity<byte[]> exportEncaissementsPdf(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les LCN d'encaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /encaissements/export/pdf.")
    @GetMapping("/encaissements/export/excel")
    public ResponseEntity<byte[]> exportEncaissementsExcel(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    @Operation(summary = "Exporter les LCN d'escompte en PDF",
            description = "Mêmes critères que GET /lcns/escomptes — sans pagination." + COLONNES_DOC)
    @GetMapping("/escomptes/export/pdf")
    public ResponseEntity<byte[]> exportEscomptesPdf(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEscomptes(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les LCN d'escompte en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /escomptes/export/pdf.")
    @GetMapping("/escomptes/export/excel")
    public ResponseEntity<byte[]> exportEscomptesExcel(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEscomptes(searchDto, FormatExport.EXCEL, colonnes);
    }

    @Operation(summary = "Exporter les LCN de décaissement en PDF",
            description = "Mêmes critères que GET /lcns/decaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/decaissements/export/pdf")
    public ResponseEntity<byte[]> exportDecaissementsPdf(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les LCN de décaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /decaissements/export/pdf.")
    @GetMapping("/decaissements/export/excel")
    public ResponseEntity<byte[]> exportDecaissementsExcel(LcnSearchDTO searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportEncaissements(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, lcnService.exportEncaissements(searchDto, format, colonnes), "lcn_encaissements");
    }

    private ResponseEntity<byte[]> exportEscomptes(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, lcnService.exportEscomptes(searchDto, format, colonnes), "lcn_escomptes");
    }

    private ResponseEntity<byte[]> exportDecaissements(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, lcnService.exportDecaissements(searchDto, format, colonnes), "lcn_decaissements");
    }
}
