package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Destinataires du courrier : adresses séparées par une virgule ou un point-virgule. */
public record EnvoiCourrierDto(
        @NotBlank(message = "Indiquez au moins un destinataire.")
        @Size(max = 1000, message = "Les destinataires sont trop longs (1000 caractères au plus).")
        String destinataires,
        @Size(max = 1000, message = "Les adresses en copie sont trop longues (1000 caractères au plus).")
        String copies
) {
}
