package staport.finance.gBanque.demandesCaution.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Caution déjà rattachée au même appel d'offres — affichée pour signaler un doublon. */
public record CautionExistanteDto(
        Long id,
        String numeroCaution,
        String banqueNom,
        BigDecimal montant,
        LocalDate dateDePrise,
        boolean active
) {
}
