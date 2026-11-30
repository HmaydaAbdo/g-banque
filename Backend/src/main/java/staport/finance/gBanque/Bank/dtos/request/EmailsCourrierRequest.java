package staport.finance.gBanque.Bank.dtos.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Adresses e-mail auxquelles le courrier des demandes de caution est envoyé pour une banque (GBAN-83 : réglées dans
 * « Les Cautions › Paramètres », onglet Courrier aux banques). Vide : aucune adresse.
 */
public record EmailsCourrierRequest(
        @Size(max = 500, message = "Les adresses e-mail sont trop longues (500 caractères au plus).")
        @Pattern(
                regexp = "^$|^[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+(\\s*[,;]\\s*[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+)*$",
                message = "Les adresses e-mail du courrier doivent être valides et séparées par une virgule ou un point-virgule."
        )
        String emailsCourrier
) {
}
