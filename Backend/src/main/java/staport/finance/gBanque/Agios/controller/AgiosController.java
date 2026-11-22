package staport.finance.gBanque.Agios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosFicheCalculResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosJournalierResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosSearchDto;
import staport.finance.gBanque.Agios.service.AgiosService;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrôleur REST du module Agios.
 *
 * <p>Thin controller — délègue toute la logique à {@link AgiosService}.
 * La gestion des exceptions est déléguée à
 * {@link staport.finance.gBanque.Agios.exceptions.AgiosExceptionHandler}.
 *
 * <h2>RBAC</h2>
 * <ul>
 *   <li>Lecture, ajout de compléments, modification — {@code DEPT_Finance:MEMBER}, {@code DEPT_Finance:DIRECTOR} ou {@code SYSTEM_ADMIN}</li>
 *   <li>Suppression et toggle statut — {@code SYSTEM_ADMIN} uniquement</li>
 * </ul>
 */
@Tag(name = "Agios", description = "Gestion des agios bancaires")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/agios")
public class AgiosController {

    private static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final AgiosService agiosService;

    public AgiosController(AgiosService agiosService) {
        this.agiosService = agiosService;
    }

    // ── Création ──────────────────────────────────────────────────────────────

    @Operation(summary = "Ajouter un complément à un agios déjà facturé")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Complément créé"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou agios non éligible"),
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @PostMapping("/{id}/complements")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<AgiosResponseDto> creerComplement(@PathVariable Long id,
                                                            @Valid @RequestBody AgiosComplementRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(agiosService.creerComplement(id, dto));
    }

    @Operation(summary = "Compléments d'un agios principal")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @GetMapping("/{id}/complements")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<List<AgiosResponseDto>> getComplements(@PathVariable Long id) {
        return ResponseEntity.ok(agiosService.getComplements(id));
    }

    // ── Lecture par ID ────────────────────────────────────────────────────────

    @Operation(summary = "Récupérer un agios par ID")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<AgiosResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(agiosService.getById(id));
    }

    // ── Détail journalier ─────────────────────────────────────────────────────

    @Operation(summary = "Détail journalier d'un agios",
            description = "Jours calculés portés par l'agios, triés par date puis par marché ; liste vide si l'agios n'a pas de calcul journalier")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @GetMapping("/{id}/journalier")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<List<AgiosJournalierResponseDto>> getDetailJournalier(@PathVariable Long id) {
        return ResponseEntity.ok(agiosService.getDetailJournalier(id));
    }

    @Operation(summary = "Fiche de calcul d'un agios sur LCN ou sur remboursement",
            description = "Période couverte, nombre de jours et éléments de la formule ; 400 si l'agios n'est ni sur LCN ni sur remboursement")
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Agios sans fiche de calcul"),
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @GetMapping("/{id}/fiche-calcul")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<AgiosFicheCalculResponseDto> getFicheCalcul(@PathVariable Long id) {
        return ResponseEntity.ok(agiosService.getFicheCalcul(id));
    }

    // ── Recherche paginée ─────────────────────────────────────────────────────

    @Operation(summary = "Rechercher des agios")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<AgiosResponseDto>> searchAgios(
            @RequestBody AgiosSearchDto dto,
            Pageable pageable) {
        return ResponseEntity.ok(agiosService.searchAgios(dto, pageable));
    }

    // ── Export PDF ────────────────────────────────────────────────────────────

    @Operation(summary = "Exporter en PDF les agios ponctuels",
            description = "Mêmes critères que POST /agios/search — sans pagination")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exportAgiosPdf(AgiosSearchDto dto) {
        byte[] pdf = agiosService.exportAgiosPdf(dto);
        String filename = "agios_" + LocalDate.now() + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", filename);
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    // ── Export Excel ──────────────────────────────────────────────────────────

    @Operation(summary = "Exporter en Excel la liste des agios",
            description = "Mêmes critères et mêmes colonnes que /export/pdf — sans pagination")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exportAgiosExcel(AgiosSearchDto dto) {
        byte[] excel = agiosService.exportAgiosExcel(dto);
        String filename = "agios_" + LocalDate.now() + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }

    // ── Modification ──────────────────────────────────────────────────────────

    @Operation(summary = "Modifier un agios")
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "404", description = "Agios ou banque introuvable")
    })
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<AgiosResponseDto> updateAgios(
            @PathVariable Long id,
            @Valid @RequestBody AgiosRequestDto dto) {
        return ResponseEntity.ok(agiosService.updateAgios(id, dto));
    }

    // ── Suppression ───────────────────────────────────────────────────────────

    @Operation(summary = "Supprimer un agios")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Agios supprimé"),
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> deleteAgios(@PathVariable Long id) {
        agiosService.deleteAgios(id);
        return ResponseEntity.noContent().build();
    }

    // ── Toggle statut ─────────────────────────────────────────────────────────

    @Operation(summary = "Basculer le statut d'un agios (PREVU ↔ PAYE)")
    @ApiResponses({
            @ApiResponse(responseCode = "404", description = "Agios introuvable")
    })
    @PatchMapping("/{id}/toggle-status")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<AgiosResponseDto> toggleStatus(@PathVariable Long id) {
        return ResponseEntity.ok(agiosService.toggleStatus(id));
    }
}
