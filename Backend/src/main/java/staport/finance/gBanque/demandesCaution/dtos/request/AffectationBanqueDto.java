package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.NotNull;

/** Banque retenue par la DAF pour une demande. */
public record AffectationBanqueDto(
        @NotNull(message = "La demande est obligatoire.") Long demandeId,
        Long banqueId
) {
}
