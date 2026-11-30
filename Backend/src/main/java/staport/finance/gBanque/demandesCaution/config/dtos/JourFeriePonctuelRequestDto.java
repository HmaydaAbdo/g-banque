package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Jour férié ponctuel à ajouter. */
public record JourFeriePonctuelRequestDto(
        @NotNull(message = "La date est obligatoire.") LocalDate date,
        @NotBlank(message = "Le libellé est obligatoire.")
        @Size(max = 120, message = "Le libellé ne peut pas dépasser 120 caractères.") String libelle
) {
}
