package staport.finance.gBanque.creditspot.dtos.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Création et modification d'un crédit spot (montants en MAD). */
public record CreditSpotRequestDto(

        @NotNull(message = "La banque est obligatoire")
        Long banqueId,

        @NotNull(message = "Le plafond est obligatoire")
        @Positive(message = "Le plafond doit être supérieur à zéro")
        @Digits(integer = 17, fraction = 2, message = "Le plafond admet au plus deux décimales")
        BigDecimal plafond,

        @NotNull(message = "Le taux annuel est obligatoire")
        @DecimalMin(value = "0", message = "Le taux annuel ne peut pas être négatif")
        @DecimalMax(value = "100", message = "Le taux annuel ne peut pas dépasser 100 %")
        @Digits(integer = 3, fraction = 4, message = "Le taux annuel admet au plus quatre décimales")
        BigDecimal tauxAnnuel,

        @NotNull(message = "La date de début est obligatoire")
        LocalDate dateDebut,

        @NotNull(message = "La date de fin est obligatoire")
        LocalDate dateFin

) {}
