package staport.finance.gBanque.moyensDePaiements.virementInternational.controller;


import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.moyensDePaiements.virementInternational.dtos.*;
import staport.finance.gBanque.moyensDePaiements.virementInternational.service.VirementInternationalService;


@Tag(name = "Virements Internationaux", description = "Gestion des virements internationaux — encaissements et décaissements, saisis manuellement (aucune synchronisation FunPaiement pour ce module)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/virements-internationaux")
@PreAuthorize(VirementInternationalController.FINANCE_OR_ADMIN)
public class VirementInternationalController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LoggerFactory.getLogger(VirementInternationalController.class);

    private final VirementInternationalService virementInternationalService;

    public VirementInternationalController(VirementInternationalService virementInternationalService) {
        this.virementInternationalService = virementInternationalService;
    }

    /* ===================== CREATE ===================== */

    @Operation(summary = "Créer un virement international (encaissement ou décaissement)")
    @PostMapping
    public ResponseEntity<VirementInternationalResponseDto> createVirementInternational(
            @Valid @RequestBody VirementInternationalRequestDto dto) {

        log.info("Demande de création d'un virement international : {}", dto);

        VirementInternationalResponseDto response =
                virementInternationalService.createVirementInternational(dto);

        log.info("Virement international créé avec succès. ID={}", response.getId());
        return ResponseEntity.ok(response);
    }

    /* ===================== UPDATE ===================== */

    @Operation(summary = "Modifier un virement international")
    @PutMapping("/{id}")
    public ResponseEntity<VirementInternationalResponseDto> updateVirementInternational(
            @PathVariable Long id,
            @Valid @RequestBody VirementInternationalRequestDto dto) {

        log.info("Demande de modification du virement international ID={} avec dto={}", id, dto);
        VirementInternationalResponseDto response =
                virementInternationalService.editVirementInternational(id, dto);
        log.info("Virement international ID={} modifié avec succès", id);
        return ResponseEntity.ok(response);
    }

    /* ===================== GET BY ID ===================== */

    @Operation(summary = "Consulter un virement international par ID")
    @GetMapping("/{id}")
    public ResponseEntity<VirementInternationalResponseDto> getVirementInternationalById(
            @PathVariable Long id) {

        log.debug("Récupération du virement international ID={}", id);
        VirementInternationalResponseDto response =
                virementInternationalService.getVirementInternationalById(id);
        return ResponseEntity.ok(response);
    }

    /* ===================== LIST / SEARCH ===================== */

    @Operation(summary = "Lister/rechercher les virements internationaux")
    @GetMapping
    public ResponseEntity<Page<VirementInternationalResponseDto>> getVirementsInternationaux(
            VirementInternationalSearchDto searchDto,
            @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {

        log.info("Recherche des virements internationaux - searchDto={}, page={}", searchDto, pageable);
        Page<VirementInternationalResponseDto> result =
                virementInternationalService.getVirementsInternationaux(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Lister les virements internationaux d'encaissement")
    @GetMapping("/encaissements")
    public ResponseEntity<Page<VirementInternationalResponseDto>> getEncaissementVirementsInternationaux(
            VirementInternationalSearchDto searchDto,
            @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {

        log.info("Recherche des virements internationaux d'encaissement - searchDto={}", searchDto);
        Page<VirementInternationalResponseDto> result =
                virementInternationalService.getEncaissementVirementsInternationaux(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Lister les virements internationaux de décaissement")
    @GetMapping("/decaissements")
    public ResponseEntity<Page<VirementInternationalResponseDto>> getDecaissementVirementsInternationaux(
            VirementInternationalSearchDto searchDto,
            @PageableDefault(size = 10, sort = "dateEmission") Pageable pageable) {

        log.info("Recherche des virements internationaux de décaissement - searchDto={}", searchDto);
        Page<VirementInternationalResponseDto> result =
                virementInternationalService.getDecaissementVirementsInternationaux(searchDto, pageable);
        return ResponseEntity.ok(result);
    }

    /* ===================== DELETE ===================== */

    @Operation(summary = "Supprimer un virement international")
    @PreAuthorize(SYSTEM_ADMIN)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVirementInternational(@PathVariable Long id) {

        log.info("Demande de suppression du virement international ID={}", id);
        virementInternationalService.deleteVirementInternational(id);
        log.info("Virement international ID={} supprimé avec succès", id);

        return ResponseEntity.noContent().build();
    }

    /* ===================== EXPORT PDF / EXCEL ===================== */

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : dateEmission, dateOperation, dateValeur, beneficiaire, emetteur, banque, montant, type, libelle, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les virements internationaux en PDF",
            description = "Mêmes critères que GET /virements-internationaux — sans pagination." + COLONNES_DOC)
    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exporterPdf(VirementInternationalSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les virements internationaux en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exporterExcel(VirementInternationalSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(VirementInternationalSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, virementInternationalService.exporter(searchDto, format, colonnes), "virements_internationaux");
    }
}
