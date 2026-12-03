package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Banques choisies par la DAF, demande par demande (validation DAF ou contrôle des lignes). */
public record AffectationsBanquesDto(
        @Valid @NotEmpty(message = "Sélectionnez au moins une demande.")
        @Size(max = 50, message = "Au plus 50 demandes peuvent être traitées en une fois.")
        List<AffectationBanqueDto> affectations
) {
}
