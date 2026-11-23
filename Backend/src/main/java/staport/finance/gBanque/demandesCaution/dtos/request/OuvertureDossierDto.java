package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Demandes à regrouper dans un document de signature (50 au maximum). */
public record OuvertureDossierDto(
        @NotEmpty(message = "Sélectionnez au moins une demande.")
        @Size(max = 50, message = "Au plus 50 demandes peuvent figurer dans un même document.")
        List<Long> demandeIds
) {
}
