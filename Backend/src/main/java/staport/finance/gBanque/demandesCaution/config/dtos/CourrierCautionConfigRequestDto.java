package staport.finance.gBanque.demandesCaution.config.dtos;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Adresses mises en copie de chaque courrier de demande de caution (séparées par une virgule ou un point-virgule). */
public record CourrierCautionConfigRequestDto(
        @Size(max = 1000, message = "Les adresses en copie sont trop longues (1000 caractères au plus).")
        @Pattern(regexp = "^$|^[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+(\\s*[,;]\\s*[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+)*$",
                message = "Les adresses en copie doivent être valides et séparées par une virgule ou un point-virgule.")
        String copies
) {
}
