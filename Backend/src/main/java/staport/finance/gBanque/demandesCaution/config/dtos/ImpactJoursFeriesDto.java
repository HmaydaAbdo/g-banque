package staport.finance.gBanque.demandesCaution.config.dtos;

import java.util.List;

/**
 * Effet d'une modification des jours fériés sur les demandes « À signer DT ». En aperçu ({@code enregistre} faux),
 * rien n'est enregistré ; sinon la modification et les nouvelles dates souhaitées sont enregistrées.
 */
public record ImpactJoursFeriesDto(
        boolean enregistre,
        List<ChangementDateSouhaiteeDto> changements
) {
}
