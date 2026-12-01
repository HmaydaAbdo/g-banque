package staport.finance.gBanque.prelevements.controller;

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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.prelevements.dtos.PrelevementRequestDto;
import staport.finance.gBanque.prelevements.dtos.PrelevementResponseDto;
import staport.finance.gBanque.prelevements.dtos.PrelevementSearchDto;
import staport.finance.gBanque.prelevements.service.PrelevementService;


@Tag(name = "Prélèvements", description = "Gestion des prélèvements bancaires")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/prelevements")
@PreAuthorize(PrelevementController.FINANCE_OR_ADMIN)
public class PrelevementController {

    static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private static final Logger log = LoggerFactory.getLogger(PrelevementController.class);
    private final PrelevementService prelevementService;

    public PrelevementController(PrelevementService prelevementService) {
        this.prelevementService = prelevementService;
        log.info("Initialisation du contrôleur Prelevement");
    }

    /**
     * Crée un nouveau prélèvement
     *
     * @param requestDto Données du prélèvement à créer
     * @return Le prélèvement créé
     */
    @Operation(summary = "Créer un prélèvement")
    @PostMapping
    public ResponseEntity<PrelevementResponseDto> createPrelevement(
            @Validated @RequestBody PrelevementRequestDto requestDto) {
        log.info("Requête REST pour créer un prélèvement - Libellé: '{}', Montant: {}, Banque ID: {}",
                requestDto.getLibelle(), requestDto.getMontant(), requestDto.getBanqueId());

        PrelevementResponseDto responseDto = prelevementService.createPrelevement(requestDto);

        log.info("Prélèvement créé avec succès - ID: {}, Statut: {}",
                responseDto.getId(), responseDto.getStatus());
        return ResponseEntity.ok(responseDto);
    }

    /**
     * Récupère un prélèvement par son ID
     *
     * @param id Identifiant du prélèvement
     * @return Le prélèvement demandé
     */
    @Operation(summary = "Consulter un prélèvement par ID")
    @GetMapping("/{id}")
    public ResponseEntity<PrelevementResponseDto> getById(@PathVariable Long id) {
        log.info("Requête REST pour récupérer le prélèvement avec ID: {}", id);

        PrelevementResponseDto responseDto = prelevementService.getById(id);

        log.debug("Prélèvement récupéré - ID: {}, Libellé: '{}', Montant: {}",
                responseDto.getId(), responseDto.getLibelle(), responseDto.getMontant());
        return ResponseEntity.ok(responseDto);
    }

    /**
     * Recherche des prélèvements selon des critères avec pagination
     *
     * @param searchDto Critères de recherche
     * @param pageable Informations de pagination
     * @return Page de prélèvements correspondant aux critères
     */
    @Operation(summary = "Rechercher des prélèvements avec pagination")
    @PostMapping("/search")
    public ResponseEntity<Page<PrelevementResponseDto>> searchPrelevements(
            @RequestBody PrelevementSearchDto searchDto,
            Pageable pageable) {
        log.info("Requête REST pour rechercher des prélèvements - Critères: {}, Page: {}, Taille: {}",
                searchDto, pageable.getPageNumber(), pageable.getPageSize());

        Page<PrelevementResponseDto> page = prelevementService.searchPrelevements(searchDto, pageable);

        log.info("Recherche terminée - {} prélèvement(s) trouvé(s) sur {} au total",
                page.getNumberOfElements(), page.getTotalElements());
        return ResponseEntity.ok(page);
    }

    /**
     * Met à jour un prélèvement existant
     *
     * @param id Identifiant du prélèvement à modifier
     * @param requestDto Nouvelles données du prélèvement
     * @return Le prélèvement mis à jour
     */
    @Operation(summary = "Modifier un prélèvement")
    @PutMapping("/{id}")
    public ResponseEntity<PrelevementResponseDto> updatePrelevement(
            @PathVariable Long id,
            @Validated @RequestBody PrelevementRequestDto requestDto) {
        log.info("Requête REST pour mettre à jour le prélèvement ID: {} - Nouveau libellé: '{}', Nouveau montant: {}",
                id, requestDto.getLibelle(), requestDto.getMontant());

        PrelevementResponseDto responseDto = prelevementService.updatePrelevement(id, requestDto);

        log.info("Prélèvement ID: {} mis à jour avec succès", id);
        return ResponseEntity.ok(responseDto);
    }

    /**
     * Supprime un prélèvement
     *
     * @param id Identifiant du prélèvement à supprimer
     * @return Réponse vide avec statut 204
     */
    @Operation(summary = "Supprimer un prélèvement")
    @PreAuthorize(SYSTEM_ADMIN)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePrelevement(@PathVariable Long id) {
        log.info("Requête REST pour supprimer le prélèvement ID: {}", id);

        prelevementService.deletePrelevement(id);

        log.info("Prélèvement ID: {} supprimé avec succès", id);
        return ResponseEntity.noContent().build();
    }

    private static final String COLONNES_DOC = " `colonnes` (optionnel, répétable) : libelle, banque, montant, dateEmission, dateOperation, dateValeur, observation, statut"
            + " — absent, vide ou sans valeur reconnue : toutes les colonnes.";

    @Operation(summary = "Exporter les prélèvements en PDF",
            description = "Mêmes critères que GET /prelevements — sans pagination." + COLONNES_DOC)
    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exporterPdf(PrelevementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.PDF, colonnes);
    }

    @Operation(summary = "Exporter les prélèvements en Excel",
            description = "Mêmes critères et même paramètre `colonnes` que /export/pdf.")
    @GetMapping("/export/excel")
    public ResponseEntity<byte[]> exporterExcel(PrelevementSearchDto searchDto,
            @RequestParam(required = false) List<String> colonnes) {
        return exporter(searchDto, FormatExport.EXCEL, colonnes);
    }

    private ResponseEntity<byte[]> exporter(PrelevementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return TableauExportService.reponse(format, prelevementService.exporter(searchDto, format, colonnes), "prelevements");
    }
}