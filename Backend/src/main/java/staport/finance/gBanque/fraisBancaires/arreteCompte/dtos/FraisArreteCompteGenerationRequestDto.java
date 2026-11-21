package staport.finance.gBanque.fraisBancaires.arreteCompte.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Trimestre pour lequel générer (rattraper) les frais d'arrêté de compte. */
public record FraisArreteCompteGenerationRequestDto(

        @NotNull(message = "L'année est obligatoire")
        @Min(value = 2020, message = "Année invalide")
        @Max(value = 2100, message = "Année invalide")
        Integer annee,

        @NotNull(message = "Le trimestre est obligatoire")
        @Min(value = 1, message = "Le trimestre doit être compris entre 1 et 4")
        @Max(value = 4, message = "Le trimestre doit être compris entre 1 et 4")
        Integer trimestre

) {}
