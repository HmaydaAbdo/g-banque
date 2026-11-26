package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Délai, en jours ouvrés, entre la date souhaitée de réception d'une caution et la date d'ouverture. */
public record DelaiOuvertureRequestDto(
        @NotNull(message = "Le nombre de jours ouvrés est obligatoire.")
        @Min(value = 1, message = "Le délai doit être d'au moins 1 jour ouvré.")
        @Max(value = 30, message = "Le délai ne peut pas dépasser 30 jours ouvrés.")
        Integer delaiJoursOuvres
) {
}
