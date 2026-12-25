package staport.finance.gBanque.leasing.endettement.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.PeriodeEndettementDTO;
import staport.finance.gBanque.leasing.endettement.services.IEndettementLeasingService;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;

import java.util.List;

/** Autorisations : celles des listes de leasing (cf. {@code docs/rbac/README.md}, chapitre Leasing). */
@Tag(name = "Endettement leasing", description = "Évolution mensuelle de l'endettement leasing")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/endettement-leasing")
public class EndettementLeasingController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String PERIODE_INVALIDE = "Année absente, hors bornes, ou fin antérieure au début";
    private static final String COLONNES = "Colonnes de montants à inclure (paramètre répétable) ; absent ou sans clé reconnue : toutes.";
    private static final String FICHIER = "endettement_leasing";

    private final IEndettementLeasingService service;

    public EndettementLeasingController(IEndettementLeasingService service) {
        this.service = service;
    }

    @Operation(summary = "Endettement leasing mois par mois",
            description = "Cumul au 31/12 précédant la période, une ligne par mois, puis le total des mois. Montants en DH TTC.")
    @ApiResponse(responseCode = "400", description = PERIODE_INVALIDE)
    @GetMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<EndettementLeasingDTO> calculer(@Valid @ParameterObject PeriodeEndettementDTO periode) {
        return ResponseEntity.ok(service.calculer(periode));
    }

    @Operation(summary = "Exporter l'endettement leasing en PDF")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @ApiResponse(responseCode = "400", description = PERIODE_INVALIDE)
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(@Valid @ParameterObject PeriodeEndettementDTO periode,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.PDF, service.exporter(periode, FormatExport.PDF, colonnes), FICHIER);
    }

    @Operation(summary = "Exporter l'endettement leasing en Excel")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = EXCEL))
    @ApiResponse(responseCode = "400", description = PERIODE_INVALIDE)
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(@Valid @ParameterObject PeriodeEndettementDTO periode,
            @Parameter(description = COLONNES) @RequestParam(required = false) List<String> colonnes) {
        return TableauExportService.reponse(FormatExport.EXCEL, service.exporter(periode, FormatExport.EXCEL, colonnes), FICHIER);
    }
}
