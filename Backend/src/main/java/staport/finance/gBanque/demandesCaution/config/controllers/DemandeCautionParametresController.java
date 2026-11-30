package staport.finance.gBanque.demandesCaution.config.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DemandeCautionParametresResponseDto;
import staport.finance.gBanque.demandesCaution.config.dtos.TauxTvaCommissionRequestDto;
import staport.finance.gBanque.demandesCaution.config.services.IDemandeCautionParametresService;

/** Paramètres du domaine Caution : lus par tout le module Caution, modifiés par l'administrateur système seul. */
@Tag(name = "Paramètres des cautions", description = "Réglages du domaine Caution (délai avant ouverture)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution/parametres")
public class DemandeCautionParametresController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";

    private final IDemandeCautionParametresService service;

    public DemandeCautionParametresController(IDemandeCautionParametresService service) {
        this.service = service;
    }

    @Operation(summary = "Lire les paramètres des cautions")
    @GetMapping
    @PreAuthorize(CAUTION_ACCESS)
    public DemandeCautionParametresResponseDto getParametres() {
        return service.getParametres();
    }

    @Operation(summary = "Modifier le délai avant ouverture", description = "Réservé à l'administrateur système ; opération auditée.")
    @ApiResponse(responseCode = "400", description = "Délai absent ou hors des bornes (1 à 30 jours ouvrés)")
    @PutMapping("/delai")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public DemandeCautionParametresResponseDto modifierDelai(@Valid @RequestBody DelaiOuvertureRequestDto dto) {
        return service.modifierDelai(dto);
    }

    @Operation(summary = "Modifier le taux de TVA des commissions sur cautions",
            description = "Réservé à l'administrateur système ; opération auditée. Sans effet sur les commissions déjà calculées.")
    @ApiResponse(responseCode = "400", description = "Taux absent ou hors des bornes (0 à 100 %)")
    @PutMapping("/tva")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public DemandeCautionParametresResponseDto modifierTauxTva(@Valid @RequestBody TauxTvaCommissionRequestDto dto) {
        return service.modifierTauxTva(dto);
    }
}
