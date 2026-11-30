package staport.finance.gBanque.demandesCaution.config.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import staport.finance.gBanque.demandesCaution.config.dtos.CalendrierJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ConfirmationFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ImpactJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ReglageFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.services.IJoursFeriesService;

import java.util.List;

/**
 * Jours fériés du domaine Caution (GBAN-82) : lus par tout le module Caution, modifiés par l'administrateur système
 * seul. Chaque modification accepte {@code apercu=true} : elle renvoie alors les dates souhaitées qui changeraient,
 * sans rien enregistrer.
 */
@Tag(name = "Jours fériés des cautions", description = "Calendrier des jours fériés exclus des jours ouvrés")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution/jours-feries")
public class JoursFeriesController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    private static final String APERCU = "Vrai : renvoie l'effet sur les demandes « À signer DT » sans rien enregistrer.";

    private final IJoursFeriesService service;

    public JoursFeriesController(IJoursFeriesService service) {
        this.service = service;
    }

    @Operation(summary = "Jours fériés d'une année et fêtes appliquées chaque année")
    @GetMapping
    @PreAuthorize(CAUTION_ACCESS)
    public CalendrierJoursFeriesDto calendrier(@RequestParam int annee) {
        return service.calendrier(annee);
    }

    @Operation(summary = "Confirmer ou corriger la date d'une fête religieuse", description = "Réservé à l'administrateur système ; opération auditée.")
    @PutMapping("/confirmations")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public ImpactJoursFeriesDto confirmer(@Valid @RequestBody ConfirmationFeteRequestDto dto,
                                          @Parameter(description = APERCU) @RequestParam(defaultValue = "false") boolean apercu) {
        return apercu ? service.apercuConfirmation(dto) : service.confirmer(dto);
    }

    @Operation(summary = "Ajouter un jour férié ponctuel", description = "Réservé à l'administrateur système ; opération auditée.")
    @PostMapping("/ponctuels")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public ImpactJoursFeriesDto ajouterPonctuel(@Valid @RequestBody JourFeriePonctuelRequestDto dto,
                                                @Parameter(description = APERCU) @RequestParam(defaultValue = "false") boolean apercu) {
        return apercu ? service.apercuAjoutPonctuel(dto) : service.ajouterPonctuel(dto);
    }

    @Operation(summary = "Retirer un jour férié ponctuel", description = "Réservé à l'administrateur système ; opération auditée.")
    @DeleteMapping("/ponctuels/{id}")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public ImpactJoursFeriesDto retirerPonctuel(@PathVariable Long id,
                                                @Parameter(description = APERCU) @RequestParam(defaultValue = "false") boolean apercu) {
        return apercu ? service.apercuRetraitPonctuel(id) : service.retirerPonctuel(id);
    }

    @Operation(summary = "Régler les fêtes de chaque année (application, nombre de jours)", description = "Réservé à l'administrateur système ; opération auditée.")
    @PutMapping("/fetes")
    @PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
    public ImpactJoursFeriesDto reglerFetes(@RequestBody List<@Valid ReglageFeteRequestDto> reglages,
                                            @Parameter(description = APERCU) @RequestParam(defaultValue = "false") boolean apercu) {
        return apercu ? service.apercuReglageFetes(reglages) : service.reglerFetes(reglages);
    }
}
