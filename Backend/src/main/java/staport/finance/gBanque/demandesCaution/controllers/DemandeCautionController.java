package staport.finance.gBanque.demandesCaution.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.services.IDemandeCautionService;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

@Tag(name = "Demandes de caution", description = "Dépôt d'une demande interne par le service Marchés")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution")
public class DemandeCautionController {

    private static final String MARCHES_MEMBER_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_MARCHES:MEMBER')";

    private final IDemandeCautionService service;

    public DemandeCautionController(IDemandeCautionService service) {
        this.service = service;
    }

    @Operation(summary = "Déposer une demande de caution", description = "Réservé au membre du département MARCHES.")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(MARCHES_MEMBER_OR_ADMIN)
    public ResponseEntity<DemandeCautionResponseDto> creer(
            @Valid @RequestPart("demande") DemandeCautionCreateDto dto,
            @RequestPart(value = "exempleModele", required = false) MultipartFile exempleModele,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.creer(dto, exempleModele, authentication.getName()));
    }

    @Operation(summary = "Lister les demandes de caution")
    @GetMapping
    @PreAuthorize(MARCHES_MEMBER_OR_ADMIN)
    public Page<DemandeCautionResponseDto> lister(
            @RequestParam(required = false) StatutDemandeCaution statut,
            @RequestParam(required = false) String recherche,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.lister(statut, recherche, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Operation(summary = "Consulter une demande de caution")
    @GetMapping("/{id}")
    @PreAuthorize(MARCHES_MEMBER_OR_ADMIN)
    public DemandeCautionResponseDto consulter(@PathVariable Long id) { return service.consulter(id); }

    @Operation(summary = "Compter les demandes par statut")
    @GetMapping("/compte")
    @PreAuthorize(MARCHES_MEMBER_OR_ADMIN)
    public long compter(@RequestParam StatutDemandeCaution statut) { return service.compter(statut); }
}
