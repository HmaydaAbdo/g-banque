package staport.finance.gBanque.moyensDePaiements.miseADisposition.controller;

import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.dtos.*;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.services.MiseADispositionService;


@Tag(name = "Mises à Disposition", description = "Gestion des mises à disposition — décaissements uniquement, alimentés par la synchronisation FunPaiement")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/misesADisposition")
@PreAuthorize(MiseADispositionController.FINANCE_OR_ADMIN)
public class MiseADispositionController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LoggerFactory.getLogger(MiseADispositionController.class);
    private final MiseADispositionService miseADispositionService;

    public MiseADispositionController(MiseADispositionService miseADispositionService) {
        this.miseADispositionService = miseADispositionService;
    }

    @Operation(summary = "Consulter une mise à disposition par ID")
    @GetMapping("/{id}")
    public ResponseEntity<MiseADispositionResponseDto> getById(@PathVariable Long id) {
        log.debug("Récupération de la mise à disposition ID: {}", id);
        MiseADispositionResponseDto response = miseADispositionService.getMiseAdispositionById(id);
        log.debug("Mise à disposition ID: {} récupérée avec succès", id);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Lister les mises à disposition de décaissement")
    @GetMapping("/decaissements")
    public ResponseEntity<Page<MiseADispositionResponseDto>> getDecaissementMisesADisposition(
            MiseADispositionSearchDto searchDto,
            @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {
        log.info("Récupération des mises à disposition de décaissement - Page: {}, Taille: {}", pageable.getPageNumber(), pageable.getPageSize());
        Page<MiseADispositionResponseDto> result = miseADispositionService.getDecaissementForMiseAdisposition(searchDto, pageable);
        log.info("Nombre de mises à disposition de décaissement récupérées: {} sur un total de {}", result.getNumberOfElements(), result.getTotalElements());
        return ResponseEntity.ok(result);
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : numero, dateEmission, dateOperation, dateValeur, beneficiaire, cinBeneficiaire, montant, banque, libelle, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les mises à disposition de décaissement en PDF",
            description = "Mêmes critères que GET /misesADisposition/decaissements — sans pagination." + COLONNES_DOC)
    @GetMapping("/decaissements/export/pdf")
    public ResponseEntity<byte[]> exportDecaissementsPdf(MiseADispositionSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les mises à disposition de décaissement en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /decaissements/export/pdf.")
    @GetMapping("/decaissements/export/excel")
    public ResponseEntity<byte[]> exportDecaissementsExcel(MiseADispositionSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportDecaissements(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportDecaissements(MiseADispositionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, miseADispositionService.exportDecaissements(searchDto, format, colonnes), "mises_a_disposition");
    }
}