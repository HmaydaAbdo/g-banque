package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Refus d'une ou plusieurs demandes par la DT ou la DAF, avec un motif commun obligatoire. */
public record RefusDemandesDto(
        @NotEmpty(message = "Sélectionnez au moins une demande.")
        @Size(max = 50, message = "Au plus 50 demandes peuvent être traitées en une fois.")
        List<Long> demandeIds,

        @NotBlank(message = "Le motif du refus est obligatoire.")
        @Size(max = 500, message = "Le motif du refus ne peut pas dépasser 500 caractères.")
        String motif
) {
}
