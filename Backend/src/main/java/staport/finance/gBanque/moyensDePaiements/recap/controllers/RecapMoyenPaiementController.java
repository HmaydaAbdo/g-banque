package staport.finance.gBanque.moyensDePaiements.recap.controllers;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.request.RecapMoyenPaiementSearchDto;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.response.AgregatedRecapMoyenPaiementDto;
import staport.finance.gBanque.moyensDePaiements.recap.services.interfaces.IRecapMoyenPaiementService;


/**
 * REST Controller pour le Recap Encaissement / Recap Décaissement des moyens de paiement.
 *
 * <p>Vue consolidée, tous statuts confondus, des 5 moyens de paiement de la section
 * "Les moyens de paiement" (Chèques, LCN, Virements nationaux, Virements internationaux, Mises à
 * disposition), toutes banques confondues avec filtre banque. Tri par défaut : date de valeur,
 * décroissant.</p>
 */
@Tag(name = "Recap Moyens de Paiement", description = "Vue consolidée encaissement/décaissement de tous les moyens de paiement")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/recap-moyens-paiement")
@PreAuthorize(RecapMoyenPaiementController.FINANCE_OR_ADMIN)
public class RecapMoyenPaiementController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";

    private final IRecapMoyenPaiementService recapMoyenPaiementService;

    public RecapMoyenPaiementController(IRecapMoyenPaiementService recapMoyenPaiementService) {
        this.recapMoyenPaiementService = recapMoyenPaiementService;
    }

    @Operation(summary = "Recap des encaissements — tous moyens de paiement, tous statuts, toutes banques")
    @GetMapping("/encaissement")
    public ResponseEntity<AgregatedRecapMoyenPaiementDto> getEncaissements(
            @PageableDefault(sort = "dateValeur", direction = Sort.Direction.DESC) Pageable pageable,
            @ModelAttribute RecapMoyenPaiementSearchDto searchDto) {

        return new ResponseEntity<>(recapMoyenPaiementService.getEncaissements(pageable, searchDto), HttpStatus.OK);
    }

    @Operation(summary = "Recap des décaissements — tous moyens de paiement, tous statuts, toutes banques")
    @GetMapping("/decaissement")
    public ResponseEntity<AgregatedRecapMoyenPaiementDto> getDecaissements(
            @PageableDefault(sort = "dateValeur", direction = Sort.Direction.DESC) Pageable pageable,
            @ModelAttribute RecapMoyenPaiementSearchDto searchDto) {

        return new ResponseEntity<>(recapMoyenPaiementService.getDecaissements(pageable, searchDto), HttpStatus.OK);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : source, banque, numero, tiers, montant, dateOperation, dateValeur, dateEcheance, statut, libelle"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter le recap des encaissements en PDF",
            description = "Mêmes critères que GET /recap-moyens-paiement/encaissement — sans pagination." + COLONNES_DOC)
    @GetMapping("/encaissement/export/pdf")
    public ResponseEntity<byte[]> exportEncaissementsPdf(RecapMoyenPaiementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter le recap des encaissements en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /encaissement/export/pdf.")
    @GetMapping("/encaissement/export/excel")
    public ResponseEntity<byte[]> exportEncaissementsExcel(RecapMoyenPaiementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportEncaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    @Operation(summary = "Exporter le recap des décaissements en PDF",
            description = "Mêmes critères que GET /recap-moyens-paiement/decaissement — sans pagination." + COLONNES_DOC)
    @GetMapping("/decaissement/export/pdf")
    public ResponseEntity<byte[]> exportDecaissementsPdf(RecapMoyenPaiementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter le recap des décaissements en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /decaissement/export/pdf.")
    @GetMapping("/decaissement/export/excel")
    public ResponseEntity<byte[]> exportDecaissementsExcel(RecapMoyenPaiementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportEncaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, recapMoyenPaiementService.exportEncaissements(searchDto, format, colonnes), "recap_encaissement_moyens_paiement");
    }

    private ResponseEntity<byte[]> exportDecaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, recapMoyenPaiementService.exportDecaissements(searchDto, format, colonnes), "recap_decaissement_moyens_paiement");
    }
}
