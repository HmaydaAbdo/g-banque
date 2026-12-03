package staport.finance.gBanque.demandesCaution.config.dtos;

import java.util.List;

/** Dates souhaitées des demandes « À valider DT » recalculées par une modification des jours fériés (GBAN-89). */
public record ImpactJoursFeriesDto(
        List<ChangementDateSouhaiteeDto> changements
) {
}
