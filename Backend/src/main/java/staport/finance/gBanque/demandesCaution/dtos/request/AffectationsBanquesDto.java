package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** Banques retenues, demande par demande. */
public record AffectationsBanquesDto(
        @Valid @NotEmpty(message = "Aucune banque à enregistrer.") List<AffectationBanqueDto> affectations
) {
}
