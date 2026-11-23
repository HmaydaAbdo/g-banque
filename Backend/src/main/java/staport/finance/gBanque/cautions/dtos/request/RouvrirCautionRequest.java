package staport.finance.gBanque.cautions.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Requête de réouverture d'une caution clôturée par erreur. Le motif est obligatoire.
 */
public record RouvrirCautionRequest(

    @NotBlank(message = "Le motif de la réouverture est obligatoire")
    @Size(max = 500, message = "Le motif ne peut pas dépasser 500 caractères")
    String motif

) {}
