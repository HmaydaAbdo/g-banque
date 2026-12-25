package staport.finance.gBanque.leasing.endettement.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Période consultée : une année ({@code anneeDebut = anneeFin}) ou une plage d'années, bornes comprises. */
public record PeriodeEndettementDTO(

        @Schema(description = "Première année affichée", example = "2026")
        @NotNull(message = "L'année de début est obligatoire")
        @Min(value = 2000, message = "L'année de début doit être comprise entre 2000 et 2100")
        @Max(value = 2100, message = "L'année de début doit être comprise entre 2000 et 2100")
        Integer anneeDebut,

        @Schema(description = "Dernière année affichée", example = "2026")
        @NotNull(message = "L'année de fin est obligatoire")
        @Min(value = 2000, message = "L'année de fin doit être comprise entre 2000 et 2100")
        @Max(value = 2100, message = "L'année de fin doit être comprise entre 2000 et 2100")
        Integer anneeFin) {
}
