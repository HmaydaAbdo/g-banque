package staport.finance.gBanque.demandesCaution.config.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigResponseDto;
import staport.finance.gBanque.demandesCaution.config.services.ICourrierCautionConfigService;

/**
 * Copies systématiques du courrier de demande de caution (page « Paramètres des cautions ») : lues par tout le module
 * Caution, modifiées par l'administrateur système seul.
 */
@Tag(name = "Configuration courrier caution", description = "Adresses mises en copie des courriers de demande de caution")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution/courrier-config")
public class CourrierCautionConfigController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";

    private final ICourrierCautionConfigService service;

    public CourrierCautionConfigController(ICourrierCautionConfigService service) {
        this.service = service;
    }

    @Operation(summary = "Récupérer la configuration du courrier de demande de caution")
    @GetMapping
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<CourrierCautionConfigResponseDto> getConfig() {
        return ResponseEntity.ok(service.getConfig());
    }

    @Operation(summary = "Modifier les adresses mises en copie")
    @PutMapping
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public ResponseEntity<CourrierCautionConfigResponseDto> update(@Valid @RequestBody CourrierCautionConfigRequestDto dto) {
        return ResponseEntity.ok(service.update(dto));
    }
}
