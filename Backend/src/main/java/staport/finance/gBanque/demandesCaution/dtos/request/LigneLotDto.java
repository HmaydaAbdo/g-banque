package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Ligne du lot à contrôler avant création. {@code exempleJoint} indique si un exemple de modèle a été
 * choisi pour cette ligne (le fichier lui-même n'est envoyé qu'à la création).
 */
public record LigneLotDto(
        @NotNull(message = "La demande est obligatoire") @Valid DemandeCautionCreateDto demande,
        boolean exempleJoint
) {
}
