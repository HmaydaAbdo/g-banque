package staport.finance.gBanque.creditspot.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.creditspot.services.SurveillanceExpirationCreditSpot;

/**
 * Déclenchement manuel de la surveillance de l'expiration des crédits spot (GBAN-71). Réservé SYSTEM_ADMIN, comme les
 * déclenchements manuels des traitements des lignes fonctionnelles, du CMT et du leasing.
 */
@Tag(name = "Batch Crédit spot", description = "Déclenchement manuel de la surveillance de l'expiration des crédits spot")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/batch/credits-spot")
public class CreditSpotBatchController {

    private final SurveillanceExpirationCreditSpot surveillance;

    public CreditSpotBatchController(SurveillanceExpirationCreditSpot surveillance) {
        this.surveillance = surveillance;
    }

    @Operation(summary = "Lancer la surveillance de l'expiration des crédits spot",
            description = "Envoie les notifications dues aux crédits actifs expirés ou proches de leur fin ; renvoie leur nombre.")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    @PostMapping("/run-expiration")
    public ResponseEntity<Map<String, Integer>> lancer() {
        return ResponseEntity.ok(Map.of("notifications", surveillance.surveiller()));
    }
}
