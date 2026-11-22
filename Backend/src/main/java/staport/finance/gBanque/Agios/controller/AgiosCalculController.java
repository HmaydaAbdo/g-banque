package staport.finance.gBanque.Agios.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.Agios.service.AgiosOrchestrateurService;

@RestController
@RequestMapping("/agios/calcul")
@Tag(name = "Agios — Calcul", description = "Déclenchement manuel du calcul des agios")
@SecurityRequirement(name = "bearerAuth")
public class AgiosCalculController {

    private static final String FINANCE_OR_ADMIN =
            "hasAnyAuthority('DEPT_Finance:MEMBER', 'DEPT_Finance:DIRECTOR', 'SYSTEM_ADMIN')";

    private final AgiosOrchestrateurService orchestrateur;

    public AgiosCalculController(AgiosOrchestrateurService orchestrateur) {
        this.orchestrateur = orchestrateur;
    }

    @PostMapping("/recalculer")
    @PreAuthorize(FINANCE_OR_ADMIN)
    @Operation(summary = "Recalcul des agios",
            description = "Même calcul que celui de nuit : période courante et périodes passées de l'année, agios payés exclus")
    public ResponseEntity<String> recalculerTout() {
        orchestrateur.calculQuotidienAutomatique();
        return ResponseEntity.ok("Recalcul des agios terminé");
    }
}
