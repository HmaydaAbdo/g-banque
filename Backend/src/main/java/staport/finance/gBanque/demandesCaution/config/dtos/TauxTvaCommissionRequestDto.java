package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Taux de TVA des commissions sur cautions, en pourcentage (GBAN-83). */
public record TauxTvaCommissionRequestDto(
        @NotNull(message = "Le taux de TVA est obligatoire.")
        @DecimalMin(value = "0", message = "Le taux de TVA ne peut pas être négatif.")
        @DecimalMax(value = "100", message = "Le taux de TVA ne peut pas dépasser 100 %.")
        @Digits(integer = 3, fraction = 2, message = "Le taux de TVA a au plus deux décimales.")
        BigDecimal tauxTvaCommission
) {
}
