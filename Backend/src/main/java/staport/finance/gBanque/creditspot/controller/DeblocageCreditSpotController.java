package staport.finance.gBanque.creditspot.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.services.IDeblocageCreditSpotService;

/**
 * Autorisations (cf. {@code docs/rbac/README.md}, chapitre Crédit spot) : Finance ou administrateur pour créer, lire,
 * modifier et exporter ; suppression et retour à « prévu » réservés à l'administrateur système.
 */
@Tag(name = "Déblocages de crédit spot", description = "Encaissements tirés sur un crédit spot")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/deblocages-credit-spot")
public class DeblocageCreditSpotController {

    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IDeblocageCreditSpotService service;

    public DeblocageCreditSpotController(IDeblocageCreditSpotService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un déblocage de crédit spot", description = "Toujours créé au statut PREVU.")
    @PostMapping
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> creer(@Valid @RequestBody DeblocageCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.creer(dto));
    }

    @Operation(summary = "Récupérer un déblocage de crédit spot")
    @GetMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Recherche paginée des déblocages de crédit spot", description = "Filtres sur tous les champs de la liste.")
    @PostMapping("/search")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<Page<DeblocageCreditSpotResponseDto>> rechercher(@RequestBody DeblocageCreditSpotSearchDto criteres,
                                                                           Pageable pageable) {
        return ResponseEntity.ok(service.rechercher(criteres, pageable));
    }

    @Operation(summary = "Modifier un déblocage de crédit spot", description = "Réservé à un déblocage PREVU ; le crédit peut changer.")
    @PutMapping("/{id}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> modifier(@PathVariable Long id,
                                                                   @Valid @RequestBody DeblocageCreditSpotRequestDto dto) {
        return ResponseEntity.ok(service.modifier(id, dto));
    }

    @Operation(summary = "Supprimer un déblocage de crédit spot", description = "Réservé SYSTEM_ADMIN ; PREVU et sans transaction liée.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remettre un déblocage payé à « prévu »",
            description = "Réservé SYSTEM_ADMIN ; annule la transaction liée. Refusé si le crédit est archivé.")
    @PatchMapping("/{id}/remettre-prevu")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<DeblocageCreditSpotResponseDto> remettrePrevu(@PathVariable Long id) {
        return ResponseEntity.ok(service.remettrePrevu(id));
    }

    @Operation(summary = "Exporter les déblocages en PDF", description = "Mêmes critères que /search, sans pagination.")
    @GetMapping("/export/pdf")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterPdf(DeblocageCreditSpotSearchDto criteres) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"deblocages_credit_spot_" + LocalDate.now() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(service.exporterPdf(criteres));
    }

    @Operation(summary = "Exporter les déblocages en Excel", description = "Mêmes critères et mêmes colonnes que le PDF.")
    @GetMapping("/export/excel")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<byte[]> exporterExcel(DeblocageCreditSpotSearchDto criteres) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"deblocages_credit_spot_" + LocalDate.now() + ".xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(service.exporterExcel(criteres));
    }
}
