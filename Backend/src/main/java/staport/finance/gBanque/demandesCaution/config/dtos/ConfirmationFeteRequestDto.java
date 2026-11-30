package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Date annoncée du premier jour d'une fête religieuse pour une année de l'hégire. */
public record ConfirmationFeteRequestDto(
        @NotNull(message = "La fête est obligatoire.") Long feteId,
        @NotNull(message = "L'année de l'hégire est obligatoire.") Integer anneeHegire,
        @NotNull(message = "La date du premier jour est obligatoire.") LocalDate premierJour
) {
}
