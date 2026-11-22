package staport.finance.gBanque.Agios.dtos;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Saisie d'un complément d'agios : débit supplémentaire facturé par la banque pour un agios déjà facturé.
 * La banque, le type, la période et l'année sont repris de l'agios principal.
 */
public record AgiosComplementRequestDto(

        @NotBlank(message = "Le libellé est obligatoire")
        @Size(max = 150, message = "Le libellé ne peut pas dépasser 150 caractères")
        String libelle,

        @NotBlank(message = "L'observation est obligatoire")
        @Size(max = 500, message = "L'observation ne peut pas dépasser 500 caractères")
        String observation,

        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être positif")
        @Digits(integer = 15, fraction = 2, message = "Le montant ne peut pas avoir plus de deux décimales")
        BigDecimal montantFacture,

        @NotNull(message = "La date d'émission est obligatoire")
        LocalDate dateEmission

) {
}
