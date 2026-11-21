package staport.finance.gBanque.fraisBancaires.arreteCompte.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Création / modification du montant du frais d'arrêté de compte d'une banque. */
public record FraisArreteCompteConfigRequestDto(

        @NotNull(message = "L'identifiant de la banque est obligatoire")
        Long banqueId,

        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "0.01", message = "Le montant doit être strictement positif")
        BigDecimal montant

) {}
