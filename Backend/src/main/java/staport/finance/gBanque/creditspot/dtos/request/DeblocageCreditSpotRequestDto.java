package staport.finance.gBanque.creditspot.dtos.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Création et modification d'un déblocage de crédit spot (montant en MAD). Le statut n'est jamais saisi. */
public record DeblocageCreditSpotRequestDto(

        @NotNull(message = "Le crédit spot est obligatoire")
        Long creditSpotId,

        @NotBlank(message = "Le libellé est obligatoire")
        @Size(max = 255, message = "Le libellé ne peut pas dépasser 255 caractères")
        String libelle,

        @NotBlank(message = "L'observation est obligatoire")
        @Size(max = 255, message = "L'observation ne peut pas dépasser 255 caractères")
        String observation,

        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être supérieur à zéro")
        @Digits(integer = 17, fraction = 2, message = "Le montant admet au plus deux décimales")
        BigDecimal montant,

        @NotNull(message = "La date d'émission est obligatoire")
        LocalDate dateEmission,

        @NotNull(message = "La date d'échéance est obligatoire")
        LocalDate dateEcheance

) {}
