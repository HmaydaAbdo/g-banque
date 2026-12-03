package staport.finance.gBanque.demandesCaution.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.services.IDemandeCautionService;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Tag(name = "Demandes de caution", description = "Demandes internes de caution (Marchés et Finance)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution")
public class DemandeCautionController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IDemandeCautionService service;

    public DemandeCautionController(IDemandeCautionService service) {
        this.service = service;
    }

    @Operation(summary = "Déposer une demande de caution", description = "Départements Finance et Marchés.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<DemandeCautionResponseDto> creer(
            @Valid @RequestPart("demande") DemandeCautionCreateDto dto,
            @RequestPart(value = "exempleModele", required = false) MultipartFile exempleModele,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.creer(dto, exempleModele, authentication.getName()));
    }

    @Operation(summary = "Modifier une demande de caution",
            description = "Un nouvel exemple est facultatif si un exemple de modèle spécifique est déjà enregistré.")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public DemandeCautionResponseDto modifier(
            @PathVariable Long id,
            @Valid @RequestPart("demande") DemandeCautionCreateDto dto,
            @RequestPart(value = "exempleModele", required = false) MultipartFile exempleModele) {
        return service.modifier(id, dto, exempleModele);
    }

    @Operation(summary = "Supprimer définitivement une demande de caution", description = "Réservé à l'administrateur système.")
    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lister les demandes de caution")
    @GetMapping
    @PreAuthorize(CAUTION_ACCESS)
    public Page<DemandeCautionResponseDto> lister(
            @RequestParam(required = false) StatutDemandeCaution statut,
            @RequestParam(required = false) String recherche,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.lister(statut, recherche, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                // GBAN-81 : ouverture la plus proche en premier (PostgreSQL place les ouvertures absentes en dernier).
                Sort.by(Sort.Order.asc("dateOuverture"), Sort.Order.desc("createdAt"))));
    }

    @Operation(summary = "Consulter une demande de caution")
    @GetMapping("/{id}")
    @PreAuthorize(CAUTION_ACCESS)
    public DemandeCautionResponseDto consulter(@PathVariable Long id) { return service.consulter(id); }

    @Operation(summary = "Compter les demandes par statut")
    @GetMapping("/compte")
    @PreAuthorize(CAUTION_ACCESS)
    public long compter(@RequestParam StatutDemandeCaution statut) { return service.compter(statut); }

    @Operation(summary = "Proposer la date souhaitée de réception",
            description = "Date d'ouverture moins le délai en jours ouvrés fixé dans les paramètres des cautions (samedis, dimanches et jours fériés exclus) ; "
                    + "si elle est déjà passée, prochain jour ouvré au plus tard la veille ouvrée de l'ouverture, et la demande est urgente.")
    @ApiResponse(responseCode = "400", description = "Date d'ouverture absente ou mal écrite (format attendu : AAAA-MM-JJ)")
    @GetMapping("/date-souhaitee-proposee")
    @PreAuthorize(CAUTION_ACCESS)
    public DateSouhaiteeProposeeDto proposerDateSouhaitee(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateOuverture) {
        return service.proposerDateSouhaitee(dateOuverture);
    }
}
