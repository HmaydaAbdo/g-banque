package staport.finance.gBanque.demandesCaution.config.dtos;

import java.time.LocalDate;

/** Date souhaitée d'une demande « À valider DT » qui change avec le nouveau calendrier des jours fériés. */
public record ChangementDateSouhaiteeDto(
        Long demandeId,
        String referenceContexte,
        LocalDate dateOuverture,
        LocalDate ancienneDate,
        LocalDate nouvelleDate
) {
}
