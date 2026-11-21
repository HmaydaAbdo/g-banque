package staport.finance.gBanque.demandesCaution.dtos.response;

import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Demande déjà enregistrée pour la même référence — affichée pour signaler un doublon. */
public record DemandeExistanteDto(
        Long id,
        String reference,
        String objet,
        TypeCautionDemande typeCaution,
        BigDecimal montantCaution,
        LocalDate dateSouhaitee,
        StatutDemandeCaution statut,
        String creePar
) {
}
