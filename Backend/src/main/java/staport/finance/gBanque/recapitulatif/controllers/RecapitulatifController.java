package staport.finance.gBanque.recapitulatif.controllers;


import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import com.lowagie.text.DocumentException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.recapitulatif.dtos.request.RecapitulatifSearchDto;
import staport.finance.gBanque.recapitulatif.dtos.response.AgregatedRecapDto;
import staport.finance.gBanque.recapitulatif.dtos.response.RecaputilatifGlobal;
import staport.finance.gBanque.recapitulatif.dtos.response.RecaputilatifItem;
import staport.finance.gBanque.recapitulatif.dtos.response.SourceRecapDto;
import staport.finance.gBanque.recapitulatif.enums.PeriodeRecap;
import staport.finance.gBanque.recapitulatif.services.interfaces.IRecapitulatifService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.transactions.enums.SensOperation;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * REST Controller du récapitulatif des encours prévisionnels.
 * Expose un endpoint paginé et triable donnant une vue consolidée des encaissements et
 * décaissements attendus jusqu'à l'horizon choisi (fin de mois par défaut, ou fin de trimestre)
 * pour une banque, ainsi que son export PDF.
 */
@Tag(name = "Récapitulatif", description = "Vue consolidée des décaissements/encaissements prévisionnels par banque, jusqu'à fin de mois ou fin de trimestre")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/recapitulatif")
@PreAuthorize(RecapitulatifController.FINANCE_OR_ADMIN)
public class RecapitulatifController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";

    private final IRecapitulatifService recapitulatifService;
    private final StaportPdfReportService staportPdfReportService;

    public RecapitulatifController(IRecapitulatifService recapitulatifService, StaportPdfReportService staportPdfReportService) {
        this.recapitulatifService = recapitulatifService;
        this.staportPdfReportService = staportPdfReportService;
    }

    /**
     * Endpoint unique du récapitulatif des encours du mois pour une banque : encaissements et
     * décaissements réunis, le sens n'étant plus qu'un critère de recherche optionnel.
     *
     * @param banqueId identifiant de la banque (obligatoire, porté par l'URL).
     * @param searchDto critères de recherche, dont le sens (facultatif).
     * @param pageable pagination et tri.
     */
    @Operation(summary = "Encaissements et décaissements prévisionnels du mois",
            description = "Le paramètre de requête `sens` est optionnel : absent, les deux sens " +
                    "sont retournés entrelacés ; ENCAISSEMENT ou DECAISSEMENT ne retourne que ce " +
                    "sens. Les totaux débit et crédit retournés suivent toujours les critères " +
                    "appliqués — le total du sens exclu vaut donc zéro. `periode` (FIN_DE_MOIS par " +
                    "défaut, FIN_DE_TRIMESTRE) fixe l'horizon quand `dateReferenceJusqua` est absent.")
    @GetMapping("/banque/{banqueId}")
    public ResponseEntity<AgregatedRecapDto> getRecapitulatif(
            @PageableDefault(sort = "dateReference", direction = Sort.Direction.DESC) Pageable pageable,
            @PathVariable Long banqueId, @ModelAttribute RecapitulatifSearchDto searchDto) {

        AgregatedRecapDto res =
                recapitulatifService.getRecapitulatifForCurrentMonthForGivenBanque(pageable, searchDto, banqueId);

        return new ResponseEntity<>(res, HttpStatus.OK);
    }


    @Operation(summary = "Encours à valider de toutes les banques jusqu'à l'horizon",
            description = "Une ligne par encours, avec sa banque (`banqueId`) et sa date de référence, triées par banque puis " +
                    "par date. `periode` : FIN_DE_MOIS (défaut) ou FIN_DE_TRIMESTRE. Alimente la page globale de la " +
                    "Trésorerie prévisionnelle (filtres par opération et jalons), en un seul appel.")
    @GetMapping("/toutes-banques")
    public ResponseEntity<List<RecaputilatifItem>> getEncoursToutesBanques(@RequestParam(required = false) PeriodeRecap periode) {
        return ResponseEntity.ok(recapitulatifService.getEncoursToutesBanques(periode));
    }


    @Operation(summary = "Indicateurs du récapitulatif par source",
            description = "Mêmes critères de recherche que GET /recapitulatif/banque/{banqueId} (hors " +
                    "pagination). Retourne, pour chaque source ayant au moins un encours : nombre " +
                    "d'opérations, total débit, total crédit et nombre d'encours échus à ce jour.")
    @GetMapping("/banque/{banqueId}/par-source")
    public ResponseEntity<List<SourceRecapDto>> getRecapitulatifParSource(
            @PathVariable Long banqueId, @ModelAttribute RecapitulatifSearchDto searchDto) {

        return ResponseEntity.ok(recapitulatifService.getRecapitulatifParSource(searchDto, banqueId));
    }


    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : sens, dateEmission, dateEcheance,"
            + " libelle, observations, debit, credit, source, idSource — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter en PDF le récapitulatif des encours prévisionnels",
            description = "Mêmes critères que GET /recapitulatif/banque/{banqueId}, filtre de sens compris — sans pagination." + COLONNES_DOC)
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @GetMapping("/banque/{banqueId}/export/pdf")
    public ResponseEntity<byte[]> exportRecapitulatifPdf(
            @PathVariable Long banqueId, @ModelAttribute RecapitulatifSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportRecapitulatif(banqueId, searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter en Excel le récapitulatif des encours prévisionnels",
            description = "Mêmes critères et même paramètre `colonnes` que /banque/{banqueId}/export/pdf.")
    @GetMapping("/banque/{banqueId}/export/excel")
    public ResponseEntity<byte[]> exportRecapitulatifExcel(
            @PathVariable Long banqueId, @ModelAttribute RecapitulatifSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exportRecapitulatif(banqueId, searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exportRecapitulatif(Long banqueId, RecapitulatifSearchDto searchDto,
                                                       FormatExport format, List<String> colonnes) {
        byte[] contenu = recapitulatifService.exportRecapitulatif(searchDto, banqueId, format, colonnes);
        return TableauExportService.reponse(format, contenu, "recapitulatif_" + segmentSens(searchDto) + "_" + banqueId);
    }

    /**
     * Segment du nom de fichier reflétant le filtre de sens appliqué à l'export ("tous" lorsque
     * aucun sens n'est filtré), pour que deux exports successifs de sens différents ne se
     * recouvrent pas dans le dossier de téléchargement de l'utilisateur.
     */
    private static String segmentSens(RecapitulatifSearchDto searchDto) {
        SensOperation sens = (searchDto != null) ? searchDto.sens() : null;
        return sens == null ? "tous" : sens.name().toLowerCase(Locale.ROOT);
    }

    @Operation(summary = "Télécharger le récapitulatif global (PDF)",
            description = "periode=A_CE_JOUR limite aux encours déjà échus/émis ; periode=FIN_DE_MOIS " +
                    "(défaut) inclut les encours jusqu'à la fin du mois en cours ; periode=FIN_DE_TRIMESTRE " +
                    "jusqu'à la fin du trimestre civil en cours.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @GetMapping("/{banqueId}/pdf")
    public ResponseEntity<byte[]> getGlobalRecapReport(
            @PathVariable Long banqueId,
            @RequestParam(defaultValue = "FIN_DE_MOIS") PeriodeRecap periode) throws DocumentException {

        // 1. Récupérer le DTO complet et calculé
        RecaputilatifGlobal recapGlobalDto = recapitulatifService.getRecapitulatifGlobal(banqueId, periode);

        // 2. Générer le fichier PDF
        byte[] pdfBytes = staportPdfReportService.generateRecapGlobalReport(recapGlobalDto, periode);

        // 3. Préparer les en-têtes de la réponse HTTP pour le téléchargement
        String banqueName = recapGlobalDto.banqueName().replaceAll("\\s+", "_");
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String filename = "Recapitulatif_Global_" + banqueName + "_" + date + ".pdf";

        HttpHeaders headers = new HttpHeaders();
        // Indiquer le type de contenu (MIME Type)
        headers.setContentType(MediaType.APPLICATION_PDF);
        // Forcer le téléchargement avec le nom de fichier spécifié
        headers.setContentDispositionFormData("attachment", filename);
        // Définir la taille du fichier
        headers.setContentLength(pdfBytes.length);

        // 4. Retourner le fichier dans la réponse
        return new ResponseEntity<>(
                pdfBytes,
                headers,
                HttpStatus.OK
        );
    }

    @Operation(summary = "Télécharger le récapitulatif global consolidé (PDF, toutes banques)",
            description = "periode=A_CE_JOUR limite aux encours déjà échus/émis ; periode=FIN_DE_MOIS " +
                    "(défaut) inclut les encours jusqu'à la fin du mois en cours ; periode=FIN_DE_TRIMESTRE " +
                    "jusqu'à la fin du trimestre civil en cours.")
    @ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @ApiResponse(responseCode = "204", description = "Aucune banque à récapituler")
    @GetMapping("/global/pdf")
    public ResponseEntity<byte[]> getGlobalRecapReportForAllBanks(
            @RequestParam(defaultValue = "FIN_DE_MOIS") PeriodeRecap periode) throws DocumentException {

        // 1. Récupérer la liste des DTOs complets pour toutes les banques.
        List<RecaputilatifGlobal> recapsGlobaux = recapitulatifService.getAllRecapitulatifsGlobaux(periode);

        if (recapsGlobaux.isEmpty()) {
            // Optionnel : Retourner une 404 ou 204 si aucune donnée n'est trouvée.
            return new ResponseEntity<>(HttpStatus.NO_CONTENT);
        }

        // 2. Générer le fichier PDF consolidé
        byte[] pdfBytes = staportPdfReportService.generateGlobalRecapForMultipleBanks(recapsGlobaux, periode);

        // 3. Préparer les en-têtes de la réponse HTTP pour le téléchargement
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String filename = "Journal_Tresorerie_Global_" + date + ".pdf";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", filename);
        headers.setContentLength(pdfBytes.length);

        // 4. Retourner le fichier dans la réponse
        return new ResponseEntity<>(
                pdfBytes,
                headers,
                HttpStatus.OK
        );
    }
}
