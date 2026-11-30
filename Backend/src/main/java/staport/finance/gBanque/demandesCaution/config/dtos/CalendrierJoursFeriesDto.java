package staport.finance.gBanque.demandesCaution.config.dtos;

import java.util.List;

/** Jours fériés d'une année et fêtes appliquées chaque année (GBAN-82). */
public record CalendrierJoursFeriesDto(
        int annee,
        List<JourFerieDto> jours,
        List<FeteFerieeDto> fetes
) {
}
