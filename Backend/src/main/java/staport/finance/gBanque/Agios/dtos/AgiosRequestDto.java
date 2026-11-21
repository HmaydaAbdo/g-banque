package staport.finance.gBanque.Agios.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.Agios.enums.TypeAgios;

/**
 * DTO de création / modification d'un agios.
 */
public record AgiosRequestDto(

        @NotBlank(message = "Le libellé est obligatoire")
        String libelle,

        @NotEmpty(message = "L'observation est obligatoire")
        String observation,

        @Positive(message = "Le montant doit être positif")
        BigDecimal montantFacture,

        @NotNull(message = "La banque est obligatoire")
        Long banqueId,

        @NotNull(message = "La date d'émission est obligatoire")
        LocalDate dateEmission,
        TypeAgios typeAgios,
        String periodicite,
        Integer periodeNumero,
        Integer annee,
        BigDecimal montantCalcule

) {
}
