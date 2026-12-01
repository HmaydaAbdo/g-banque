package staport.finance.gBanque.moyensDePaiements.cheques.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.cheques.dtos.*;
import staport.finance.gBanque.moyensDePaiements.cheques.services.ChequeService;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;

import java.util.List;

/**
 * Contrôleur REST du module Chèque.
 *
 * <p>Thin controller — aucune logique métier, délègue à {@link ChequeService}.
 * La gestion des exceptions est déléguée à {@code ChequeExceptionHandler}.
 */
@Tag(name = "Chèques", description = "Gestion des chèques d'encaissement et de décaissement")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/cheques")
@PreAuthorize(ChequeController.FINANCE_OR_ADMIN)
public class ChequeController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final ChequeService chequeService;

    public ChequeController(ChequeService chequeService) {
        this.chequeService = chequeService;
    }

    @Operation(summary = "Créer un chèque d'encaissement")
    @PostMapping
    public ResponseEntity<ChequeResponseDto> createCheque(@RequestBody ChequeRequestDto requestDto) {
        return ResponseEntity.ok(chequeService.createEncaissementCheque(requestDto));
    }

    @Operation(summary = "Modifier un chèque d'encaissement")
    @PutMapping("/{id}")
    public ResponseEntity<ChequeResponseDto> updateCheque(@PathVariable Long id, @RequestBody ChequeRequestDto requestDto) {
        return ResponseEntity.ok(chequeService.editEncaissementCheque(id, requestDto));
    }

    @Operation(summary = "Récupérer un chèque par ID")
    @GetMapping("/{id}")
    public ResponseEntity<ChequeResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(chequeService.getChequeById(id));
    }

    @Operation(summary = "Supprimer un chèque", description = "Réservé SYSTEM_ADMIN. Bloqué si le chèque est déjà réglé.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteCheque(@PathVariable Long id) {
        chequeService.deleteCheque(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lister les chèques de décaissement")
    @GetMapping("/decaissements")
    public ResponseEntity<Page<ChequeResponseDto>> getAllDecaissement(ChequeSearchDto searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        return ResponseEntity.ok(chequeService.getAllDecaissement(searchDto, pageable));
    }

    @Operation(summary = "Lister les chèques d'encaissement")
    @GetMapping("/encaissements")
    public ResponseEntity<Page<ChequeResponseDto>> getAllEncaissement(ChequeSearchDto searchDto, @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        return ResponseEntity.ok(chequeService.getAllEncaissement(searchDto, pageable));
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : numero, dateEmission, dateEcheance, dateOperation, dateValeur, montant, emetteur, beneficiaire, banque, libelle, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les chèques d'encaissement en PDF",
            description = "Mêmes critères que GET /cheques/encaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/encaissements/export/pdf")
    public ResponseEntity<byte[]> exportEncaissementsPdf(ChequeSearchDto searchDto,
                                                         @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les chèques d'encaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /encaissements/export/pdf.")
    @GetMapping("/encaissements/export/excel")
    public ResponseEntity<byte[]> exportEncaissementsExcel(ChequeSearchDto searchDto,
                                                           @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    @Operation(summary = "Exporter les chèques de décaissement en PDF",
            description = "Mêmes critères que GET /cheques/decaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/decaissements/export/pdf")
    public ResponseEntity<byte[]> exportDecaissementsPdf(ChequeSearchDto searchDto,
                                                         @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les chèques de décaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /decaissements/export/pdf.")
    @GetMapping("/decaissements/export/excel")
    public ResponseEntity<byte[]> exportDecaissementsExcel(ChequeSearchDto searchDto,
                                                           @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportEncaissements(ChequeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format,
                chequeService.exportEncaissements(searchDto, format, colonnes), "cheques_encaissements");
    }

    private ResponseEntity<byte[]> exportDecaissements(ChequeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format,
                chequeService.exportDecaissements(searchDto, format, colonnes), "cheques_decaissements");
    }
}
