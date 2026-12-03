package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Demandes cochées : à imprimer ensemble ou à valider en une fois (50 au maximum). */
public record SelectionDemandesDto(
        @NotEmpty(message = "Sélectionnez au moins une demande.")
        @Size(max = 50, message = "Au plus 50 demandes peuvent être traitées en une fois.")
        List<Long> demandeIds
) {
}
