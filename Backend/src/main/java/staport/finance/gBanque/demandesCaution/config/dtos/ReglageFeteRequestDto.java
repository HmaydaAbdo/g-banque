package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Application d'une fête et nombre de jours (modifiable pour une fête religieuse seulement). */
public record ReglageFeteRequestDto(
        @NotNull(message = "La fête est obligatoire.") Long id,
        @NotNull(message = "Indiquez si la fête est appliquée.") Boolean active,
        @NotNull(message = "Le nombre de jours est obligatoire.")
        @Min(value = 1, message = "Une fête dure au moins 1 jour.")
        @Max(value = 5, message = "Une fête ne peut pas dépasser 5 jours.") Integer nombreJours
) {
}
