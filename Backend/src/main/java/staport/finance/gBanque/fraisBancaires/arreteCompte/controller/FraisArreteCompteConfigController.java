package staport.finance.gBanque.fraisBancaires.arreteCompte.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigRequestDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigResponseDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.service.IFraisArreteCompteConfigService;

import java.util.List;

/** Administration du montant du frais d'arrêté de compte par banque — réservé à {@code SYSTEM_ADMIN}. */
@Tag(name = "Configuration frais d'arrêté de compte", description = "Montant du frais d'arrêté de compte par banque")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/frais-bancaires/arrete-compte-config")
@PreAuthorize("hasAuthority('SYSTEM_ADMIN')")
public class FraisArreteCompteConfigController {

    private static final Logger log = LoggerFactory.getLogger(FraisArreteCompteConfigController.class);

    private final IFraisArreteCompteConfigService service;

    public FraisArreteCompteConfigController(IFraisArreteCompteConfigService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les configurations de frais d'arrêté de compte")
    @GetMapping
    public ResponseEntity<List<FraisArreteCompteConfigResponseDto>> findAll() {
        log.info("GET /frais-bancaires/arrete-compte-config");
        return ResponseEntity.ok(service.findAll());
    }

    @Operation(summary = "Créer la configuration d'une banque")
    @PostMapping
    public ResponseEntity<FraisArreteCompteConfigResponseDto> create(@Valid @RequestBody FraisArreteCompteConfigRequestDto dto) {
        log.info("POST /frais-bancaires/arrete-compte-config — banqueId={}", dto.banqueId());
        return new ResponseEntity<>(service.create(dto), HttpStatus.CREATED);
    }

    @Operation(summary = "Modifier la configuration d'une banque")
    @PutMapping("/{id}")
    public ResponseEntity<FraisArreteCompteConfigResponseDto> update(@PathVariable Long id,
                                                                     @Valid @RequestBody FraisArreteCompteConfigRequestDto dto) {
        log.info("PUT /frais-bancaires/arrete-compte-config/{}", id);
        return ResponseEntity.ok(service.update(id, dto));
    }

    @Operation(summary = "Supprimer la configuration d'une banque")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("DELETE /frais-bancaires/arrete-compte-config/{}", id);
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
